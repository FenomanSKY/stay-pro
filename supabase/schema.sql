-- [Diubah oleh Gemini - 2026-12-06] Membuat skema database PostgreSQL + RLS + RPC Supabase untuk Stay Pro v1.0
-- Jalankan berkas ini langsung di Supabase SQL Editor (atau via Supabase CLI migrations).
-- Aman dijalankan ulang (idempotent untuk fungsi, trigger, dan kebijakan RLS).

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ============================================================================
-- 1. FUNGSI UTILITAS UPDATED_AT
-- ============================================================================
CREATE OR REPLACE FUNCTION public.set_updated_at()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    NEW.updated_at = now();
    RETURN NEW;
END;
$$;

-- ============================================================================
-- 2. PROFILES (1:1 dengan auth.users — pengaturan personal & maskot)
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.profiles (
    id                  UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    display_name        TEXT,
    daily_scroll_limit  INTEGER NOT NULL DEFAULT 40 CHECK (daily_scroll_limit >= 0),
    daily_exp_target    INTEGER NOT NULL DEFAULT 100 CHECK (daily_exp_target BETWEEN 10 AND 10000),
    max_frozen_days     INTEGER NOT NULL DEFAULT 3 CHECK (max_frozen_days BETWEEN 1 AND 7),
    berapi_task_ratio   NUMERIC(3, 2) NOT NULL DEFAULT 0.80 CHECK (berapi_task_ratio > 0 AND berapi_task_ratio <= 1),
    timezone            TEXT NOT NULL DEFAULT 'Asia/Jakarta',
    mascot_name         TEXT NOT NULL DEFAULT 'Sora',
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

DROP TRIGGER IF EXISTS trg_profiles_updated_at ON public.profiles;
CREATE TRIGGER trg_profiles_updated_at
    BEFORE UPDATE ON public.profiles
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

-- ============================================================================
-- 3. DEVICES (Perangkat Android & Windows milik user)
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.devices (
    id            UUID PRIMARY KEY,
    user_id       UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    device_name   TEXT NOT NULL,
    os_type       TEXT NOT NULL CHECK (os_type IN ('android', 'windows')),
    app_version   TEXT,
    last_seen_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_devices_user_id ON public.devices(user_id);

-- ============================================================================
-- 4. SCROLL_BUCKETS (Agregat scroll per jam per perangkat — bebas bentrok)
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.scroll_buckets (
    id            BIGSERIAL PRIMARY KEY,
    user_id       UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    device_id     UUID NOT NULL REFERENCES public.devices(id) ON DELETE CASCADE,
    platform      TEXT NOT NULL CHECK (platform IN ('tiktok', 'yt_shorts', 'ig_reels', 'other')),
    bucket_hour   TIMESTAMPTZ NOT NULL,
    scroll_count  INTEGER NOT NULL DEFAULT 0 CHECK (scroll_count >= 0),
    duration_sec  INTEGER NOT NULL DEFAULT 0 CHECK (duration_sec >= 0),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_scroll_buckets_key UNIQUE (user_id, device_id, platform, bucket_hour),
    CONSTRAINT chk_scroll_bucket_hour_utc CHECK (
        bucket_hour = (date_trunc('hour', bucket_hour AT TIME ZONE 'UTC') AT TIME ZONE 'UTC')
    )
);

CREATE INDEX IF NOT EXISTS idx_scroll_buckets_user_hour
    ON public.scroll_buckets(user_id, bucket_hour DESC);

DROP TRIGGER IF EXISTS trg_scroll_buckets_updated_at ON public.scroll_buckets;
CREATE TRIGGER trg_scroll_buckets_updated_at
    BEFORE UPDATE ON public.scroll_buckets
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

-- ============================================================================
-- 5. TASKS (Catatan & jadwal tugas harian)
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.tasks (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    title           TEXT NOT NULL CHECK (char_length(trim(title)) > 0),
    notes           TEXT,
    scheduled_date  DATE NOT NULL,
    difficulty      TEXT NOT NULL DEFAULT 'sedang' CHECK (difficulty IN ('ringan', 'sedang', 'berat', 'epik', 'boss')),
    exp_reward      INTEGER NOT NULL DEFAULT 30 CHECK (exp_reward BETWEEN 5 AND 1000),
    is_priority     BOOLEAN NOT NULL DEFAULT false,
    is_completed    BOOLEAN NOT NULL DEFAULT false,
    completed_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_tasks_user_date
    ON public.tasks(user_id, scheduled_date DESC);

DROP TRIGGER IF EXISTS trg_tasks_updated_at ON public.tasks;
CREATE TRIGGER trg_tasks_updated_at
    BEFORE UPDATE ON public.tasks
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

-- ============================================================================
-- 6. FOCUS_SESSIONS (Sesi Focus Mode & sinkronisasi penguncian lintas OS)
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.focus_sessions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    device_id       UUID REFERENCES public.devices(id) ON DELETE SET NULL,
    task_id         UUID REFERENCES public.tasks(id) ON DELETE SET NULL,
    target_minutes  INTEGER NOT NULL CHECK (target_minutes > 0),
    status          TEXT NOT NULL CHECK (status IN ('active', 'completed', 'aborted')),
    started_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    ended_at        TIMESTAMPTZ,
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_focus_sessions_user_status
    ON public.focus_sessions(user_id, status, started_at DESC);

DROP TRIGGER IF EXISTS trg_focus_sessions_updated_at ON public.focus_sessions;
CREATE TRIGGER trg_focus_sessions_updated_at
    BEFORE UPDATE ON public.focus_sessions
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

-- ============================================================================
-- 7. ACTIVITY_SUGGESTIONS (Saran aktivitas produktif / hobi pengganti scroll)
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.activity_suggestions (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    title         TEXT NOT NULL CHECK (char_length(trim(title)) > 0),
    category      TEXT NOT NULL CHECK (category IN ('fisik', 'belajar', 'hobi', 'sosial', 'istirahat', 'lainnya')),
    exp_reward    INTEGER NOT NULL DEFAULT 15 CHECK (exp_reward BETWEEN 5 AND 1000),
    is_active     BOOLEAN NOT NULL DEFAULT true,
    times_chosen  INTEGER NOT NULL DEFAULT 0 CHECK (times_chosen >= 0),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_activity_suggestions_user
    ON public.activity_suggestions(user_id, is_active);

-- ============================================================================
-- 8. DAILY_SCORES (Rekap harian, Skor 3 Level Api, Streak Freeze/Thaw, Maskot)
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.daily_scores (
    id                       BIGSERIAL PRIMARY KEY,
    user_id                  UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    score_date               DATE NOT NULL,
    total_scroll             INTEGER NOT NULL DEFAULT 0 CHECK (total_scroll >= 0),
    android_scroll           INTEGER NOT NULL DEFAULT 0 CHECK (android_scroll >= 0),
    windows_scroll           INTEGER NOT NULL DEFAULT 0 CHECK (windows_scroll >= 0),
    daily_scroll_limit       INTEGER NOT NULL CHECK (daily_scroll_limit >= 0),
    tasks_total              INTEGER NOT NULL DEFAULT 0 CHECK (tasks_total >= 0),
    tasks_completed          INTEGER NOT NULL DEFAULT 0 CHECK (tasks_completed >= 0),
    focus_sessions_completed INTEGER NOT NULL DEFAULT 0 CHECK (focus_sessions_completed >= 0),
    daily_exp_earned         INTEGER NOT NULL DEFAULT 0 CHECK (daily_exp_earned >= 0),
    daily_exp_target         INTEGER NOT NULL DEFAULT 100 CHECK (daily_exp_target >= 10),
    flame_level              TEXT NOT NULL CHECK (flame_level IN ('berapi_api', 'api_sedang', 'abu_gosong')),
    streak_state             TEXT NOT NULL CHECK (streak_state IN ('active', 'frozen', 'thawed', 'reset')),
    streak_count             INTEGER NOT NULL DEFAULT 0 CHECK (streak_count >= 0),
    frozen_days_consecutive  INTEGER NOT NULL DEFAULT 0 CHECK (frozen_days_consecutive BETWEEN 0 AND 7), -- v1 batas default 3 hari beku
    mascot_state             TEXT NOT NULL CHECK (
        mascot_state IN (
            'mascot_normal',
            'mascot_berapi',
            'mascot_api_sedang',
            'mascot_selesai',
            'mascot_focus',
            'mascot_frozen_1',
            'mascot_frozen_2',
            'mascot_frozen_3',
            'mascot_abu_gosong',
            'mascot_bosan'
        )
    ),
    updated_at               TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_daily_scores_user_date UNIQUE (user_id, score_date)
);

CREATE INDEX IF NOT EXISTS idx_daily_scores_user_date
    ON public.daily_scores(user_id, score_date DESC);

DROP TRIGGER IF EXISTS trg_daily_scores_updated_at ON public.daily_scores;
CREATE TRIGGER trg_daily_scores_updated_at
    BEFORE UPDATE ON public.daily_scores
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

-- ============================================================================
-- 8B. DAILY_NOTES (Catatan harian & rencana tanggal mendatang di Kalender)
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.daily_notes (
    id          BIGSERIAL PRIMARY KEY,
    user_id     UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    note_date   DATE NOT NULL,
    content     TEXT NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_daily_notes_user_date UNIQUE (user_id, note_date)
);

CREATE INDEX IF NOT EXISTS idx_daily_notes_user_date
    ON public.daily_notes(user_id, note_date DESC);

DROP TRIGGER IF EXISTS trg_daily_notes_updated_at ON public.daily_notes;
CREATE TRIGGER trg_daily_notes_updated_at
    BEFORE UPDATE ON public.daily_notes
    FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();

-- ============================================================================
-- 8C. XP_LEDGER (Catatan poin EXP MMORPG dari Tugas, Aktivitas, & Focus Mode)
-- ============================================================================
CREATE TABLE IF NOT EXISTS public.xp_ledger (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    source_type  TEXT NOT NULL CHECK (source_type IN ('task', 'activity', 'focus')),
    source_id    TEXT NOT NULL,
    title        TEXT NOT NULL,
    exp_amount   INTEGER NOT NULL CHECK (exp_amount > 0),
    earned_date  DATE NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_xp_ledger_user_date
    ON public.xp_ledger(user_id, earned_date DESC);

-- ============================================================================
-- 9. ROW LEVEL SECURITY (RLS) — Setiap user hanya mengakses datanya sendiri
-- ============================================================================
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.devices ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.scroll_buckets ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.tasks ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.focus_sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.activity_suggestions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.daily_scores ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.daily_notes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.xp_ledger ENABLE ROW LEVEL SECURITY;

-- Profiles
DROP POLICY IF EXISTS "profiles_own_all" ON public.profiles;
CREATE POLICY "profiles_own_all" ON public.profiles
    FOR ALL
    USING (auth.uid() = id)
    WITH CHECK (auth.uid() = id);

-- Devices
DROP POLICY IF EXISTS "devices_own_all" ON public.devices;
CREATE POLICY "devices_own_all" ON public.devices
    FOR ALL
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

-- Scroll Buckets
DROP POLICY IF EXISTS "scroll_buckets_own_all" ON public.scroll_buckets;
CREATE POLICY "scroll_buckets_own_all" ON public.scroll_buckets
    FOR ALL
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

-- Tasks
DROP POLICY IF EXISTS "tasks_own_all" ON public.tasks;
CREATE POLICY "tasks_own_all" ON public.tasks
    FOR ALL
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

-- Focus Sessions
DROP POLICY IF EXISTS "focus_sessions_own_all" ON public.focus_sessions;
CREATE POLICY "focus_sessions_own_all" ON public.focus_sessions
    FOR ALL
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

-- Activity Suggestions
DROP POLICY IF EXISTS "activity_suggestions_own_all" ON public.activity_suggestions;
CREATE POLICY "activity_suggestions_own_all" ON public.activity_suggestions
    FOR ALL
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

-- Daily Scores
DROP POLICY IF EXISTS "daily_scores_own_all" ON public.daily_scores;
CREATE POLICY "daily_scores_own_all" ON public.daily_scores
    FOR ALL
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

-- Daily Notes
DROP POLICY IF EXISTS "daily_notes_own_all" ON public.daily_notes;
CREATE POLICY "daily_notes_own_all" ON public.daily_notes
    FOR ALL
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

-- XP Ledger
DROP POLICY IF EXISTS "xp_ledger_own_all" ON public.xp_ledger;
CREATE POLICY "xp_ledger_own_all" ON public.xp_ledger
    FOR ALL
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

-- ============================================================================
-- 10. AUTO-ONBOARDING TRIGGER (Profil bawaan + 5 saran aktivitas pemula)
-- ============================================================================
CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    INSERT INTO public.profiles (id, display_name)
    VALUES (NEW.id, COALESCE(NEW.raw_user_meta_data->>'full_name', split_part(NEW.email, '@', 1)))
    ON CONFLICT (id) DO NOTHING;

    INSERT INTO public.activity_suggestions (user_id, title, category, exp_reward)
    VALUES
        (NEW.id, 'Push-up atau peregangan ringan selama 5 menit', 'fisik', 15),
        (NEW.id, 'Jalan keluar menghirup udara segar 10 menit tanpa HP', 'fisik', 25),
        (NEW.id, 'Baca 5 halaman buku atau catatan belajar', 'belajar', 20),
        (NEW.id, 'Minum segelas air & rapikan meja kerja', 'istirahat', 10),
        (NEW.id, 'Latihan satu hobi baru selama 15 menit', 'hobi', 30);

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
    AFTER INSERT ON auth.users
    FOR EACH ROW EXECUTE FUNCTION public.handle_new_user();

-- ============================================================================
-- 11. RPC IDEMPOTENT BATCH SYNC (Anti double-count & anti paket tertukar)
-- ============================================================================
CREATE OR REPLACE FUNCTION public.upsert_scroll_bucket(
    p_device_id    UUID,
    p_platform     TEXT,
    p_bucket_hour  TIMESTAMPTZ,
    p_scroll_count INTEGER,
    p_duration_sec INTEGER DEFAULT 0
)
RETURNS public.scroll_buckets
LANGUAGE plpgsql
SECURITY INVOKER
SET search_path = public
AS $$
DECLARE
    v_user_id     UUID := auth.uid();
    v_bucket_utc  TIMESTAMPTZ;
    v_result      public.scroll_buckets;
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Unauthorized: user not authenticated';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM public.devices
        WHERE id = p_device_id AND user_id = v_user_id
    ) THEN
        RAISE EXCEPTION 'Invalid device_id for current user';
    END IF;

    v_bucket_utc := date_trunc('hour', p_bucket_hour AT TIME ZONE 'UTC') AT TIME ZONE 'UTC';

    INSERT INTO public.scroll_buckets (
        user_id, device_id, platform, bucket_hour, scroll_count, duration_sec
    )
    VALUES (
        v_user_id, p_device_id, p_platform, v_bucket_utc, GREATEST(p_scroll_count, 0), GREATEST(p_duration_sec, 0)
    )
    ON CONFLICT (user_id, device_id, platform, bucket_hour)
    DO UPDATE SET
        scroll_count = GREATEST(public.scroll_buckets.scroll_count, EXCLUDED.scroll_count),
        duration_sec = GREATEST(public.scroll_buckets.duration_sec, EXCLUDED.duration_sec),
        updated_at   = now()
    RETURNING * INTO v_result;

    UPDATE public.devices
    SET last_seen_at = now()
    WHERE id = p_device_id AND user_id = v_user_id;

    RETURN v_result;
END;
$$;

-- ============================================================================
-- 12. RPC RINGKASAN SCROLL LINTAS PERANGKAT (Untuk Dashboard Android & Windows)
-- ============================================================================
CREATE OR REPLACE FUNCTION public.get_scroll_summary(
    p_start TIMESTAMPTZ,
    p_end   TIMESTAMPTZ
)
RETURNS TABLE (
    total_scroll   BIGINT,
    android_scroll BIGINT,
    windows_scroll BIGINT,
    tiktok_scroll  BIGINT,
    shorts_scroll  BIGINT,
    reels_scroll   BIGINT,
    total_duration BIGINT
)
LANGUAGE sql
SECURITY INVOKER
SET search_path = public
AS $$
    SELECT
        COALESCE(SUM(sb.scroll_count), 0)::BIGINT AS total_scroll,
        COALESCE(SUM(sb.scroll_count) FILTER (WHERE d.os_type = 'android'), 0)::BIGINT AS android_scroll,
        COALESCE(SUM(sb.scroll_count) FILTER (WHERE d.os_type = 'windows'), 0)::BIGINT AS windows_scroll,
        COALESCE(SUM(sb.scroll_count) FILTER (WHERE sb.platform = 'tiktok'), 0)::BIGINT AS tiktok_scroll,
        COALESCE(SUM(sb.scroll_count) FILTER (WHERE sb.platform = 'yt_shorts'), 0)::BIGINT AS shorts_scroll,
        COALESCE(SUM(sb.scroll_count) FILTER (WHERE sb.platform = 'ig_reels'), 0)::BIGINT AS reels_scroll,
        COALESCE(SUM(sb.duration_sec), 0)::BIGINT AS total_duration
    FROM public.scroll_buckets sb
    JOIN public.devices d ON d.id = sb.device_id
    WHERE sb.user_id = auth.uid()
      AND sb.bucket_hour >= p_start
      AND sb.bucket_hour < p_end;
$$;
