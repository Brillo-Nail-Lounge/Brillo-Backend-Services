-- Brillo staff-service schema (v1).
--
-- staff-service shares booking_db with booking-service so the front-desk queue
-- and the customer-visible booking status stay in sync. This migration must be
-- safe whether it runs before booking-service (Hibernate ddl-auto=update) has
-- created the shared bookings table or after it. All shared-table statements
-- are therefore guarded with IF NOT EXISTS.

-- ── Staff accounts, devices, PINs and sessions ──────────────────────────────

CREATE TABLE IF NOT EXISTS staff_accounts (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  email TEXT NOT NULL UNIQUE,
  password_hash TEXT NOT NULL,
  role TEXT NOT NULL CHECK (role IN ('OWNER', 'MANAGER', 'FRONT_DESK', 'STYLIST')),
  is_active BOOLEAN NOT NULL DEFAULT true,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  last_login_at TIMESTAMPTZ,
  failed_login_attempts INTEGER NOT NULL DEFAULT 0,
  locked_until TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS devices (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  type TEXT NOT NULL CHECK (type IN ('ANDROID_TABLET', 'IPAD', 'WEB')),
  enrollment_token_hash TEXT UNIQUE,
  enrollment_token_expiry TIMESTAMPTZ,
  device_secret_hash TEXT,
  last_seen_at TIMESTAMPTZ,
  status TEXT NOT NULL DEFAULT 'PENDING'
    CHECK (status IN ('PENDING', 'ENROLLED', 'ONLINE', 'OFFLINE', 'REVOKED')),
  current_staff_id TEXT REFERENCES staff_accounts(id) ON DELETE SET NULL,
  activated_at TIMESTAMPTZ,
  revoked_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS staff_pins (
  id TEXT PRIMARY KEY,
  staff_account_id TEXT NOT NULL REFERENCES staff_accounts(id) ON DELETE CASCADE,
  pin_hash TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  expires_at TIMESTAMPTZ,
  is_revoked BOOLEAN NOT NULL DEFAULT false,
  revoked_at TIMESTAMPTZ,
  revoked_by TEXT REFERENCES staff_accounts(id)
);

CREATE TABLE IF NOT EXISTS staff_sessions (
  id TEXT PRIMARY KEY,
  staff_account_id TEXT NOT NULL REFERENCES staff_accounts(id) ON DELETE CASCADE,
  device_id TEXT REFERENCES devices(id) ON DELETE CASCADE,
  refresh_token_hash TEXT NOT NULL UNIQUE,
  ip_address TEXT,
  user_agent TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  expires_at TIMESTAMPTZ NOT NULL,
  last_used_at TIMESTAMPTZ,
  revoked_at TIMESTAMPTZ,
  revoked_by TEXT REFERENCES staff_accounts(id),
  revoked_reason TEXT
);

-- details is TEXT (JSON string) and ip_address is TEXT rather than JSONB/INET
-- so the JPA String bindings work identically on PostgreSQL and H2.
CREATE TABLE IF NOT EXISTS audit_log (
  id TEXT PRIMARY KEY,
  staff_account_id TEXT REFERENCES staff_accounts(id),
  device_id TEXT REFERENCES devices(id),
  action TEXT NOT NULL,
  entity_type TEXT NOT NULL,
  entity_id TEXT,
  details TEXT DEFAULT '{}',
  ip_address TEXT,
  user_agent TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS staff_pins_staff_idx ON staff_pins (staff_account_id);
CREATE INDEX IF NOT EXISTS staff_sessions_staff_idx ON staff_sessions (staff_account_id, revoked_at);
CREATE INDEX IF NOT EXISTS staff_sessions_device_idx ON staff_sessions (device_id, revoked_at);
CREATE INDEX IF NOT EXISTS audit_log_created_idx ON audit_log (created_at DESC);
CREATE INDEX IF NOT EXISTS audit_log_staff_idx ON audit_log (staff_account_id, created_at DESC);
CREATE INDEX IF NOT EXISTS audit_log_action_idx ON audit_log (action);

-- ── Shared bookings table ───────────────────────────────────────────────────
-- Owned by booking-service (Hibernate ddl-auto=update); created here if the
-- staff-service starts first on a fresh database. Customer-visible status stays
-- UPCOMING/COMPLETED/CANCELLED while the staff workflow lives in staff_status.

CREATE TABLE IF NOT EXISTS bookings (
  id TEXT PRIMARY KEY,
  customer_id TEXT NOT NULL,
  customer_name TEXT,
  customer_email TEXT,
  service_id BIGINT,
  service_name TEXT,
  service_description TEXT,
  stylist_name TEXT,
  price_amount NUMERIC(10, 2),
  appointment_date TEXT NOT NULL,
  appointment_time TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'UPCOMING',
  staff_status TEXT NOT NULL DEFAULT 'UPCOMING',
  assigned_staff_id TEXT REFERENCES staff_accounts(id) ON DELETE SET NULL,
  checked_in_at TIMESTAMPTZ,
  started_at TIMESTAMPTZ,
  completed_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE bookings ADD COLUMN IF NOT EXISTS customer_name TEXT;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS customer_email TEXT;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS service_name TEXT;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS service_description TEXT;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS stylist_name TEXT;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS price_amount NUMERIC(10, 2);
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS staff_status TEXT;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS assigned_staff_id TEXT;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS checked_in_at TIMESTAMPTZ;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS started_at TIMESTAMPTZ;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS completed_at TIMESTAMPTZ;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ DEFAULT now();

UPDATE bookings
SET staff_status = CASE
  WHEN status IN ('COMPLETED', 'CANCELLED') THEN status
  ELSE 'UPCOMING'
END
WHERE staff_status IS NULL;

-- Normalise any legacy staff-only states out of the customer-visible column.
UPDATE bookings
SET status = 'UPCOMING'
WHERE status NOT IN ('UPCOMING', 'COMPLETED', 'CANCELLED');

ALTER TABLE bookings
  ALTER COLUMN staff_status SET DEFAULT 'UPCOMING',
  ALTER COLUMN staff_status SET NOT NULL;

-- Replace any pre-existing status checks with the customer and staff sets.
DO $$
DECLARE
  existing_check RECORD;
BEGIN
  FOR existing_check IN
    SELECT conname
    FROM pg_constraint
    WHERE conrelid = 'bookings'::regclass
      AND contype = 'c'
      AND pg_get_constraintdef(oid) LIKE '%status%'
  LOOP
    EXECUTE format('ALTER TABLE bookings DROP CONSTRAINT %I', existing_check.conname);
  END LOOP;
END $$;

ALTER TABLE bookings ADD CONSTRAINT bookings_status_check
  CHECK (status IN ('UPCOMING', 'COMPLETED', 'CANCELLED'));
ALTER TABLE bookings ADD CONSTRAINT bookings_staff_status_check
  CHECK (staff_status IN (
    'REQUESTED', 'CONFIRMED', 'UPCOMING', 'CHECKED_IN',
    'IN_SERVICE', 'COMPLETED', 'CANCELLED', 'NO_SHOW'
  ));

-- The table may have been created by Hibernate without the staff FK.
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1
    FROM pg_constraint
    WHERE conname = 'bookings_assigned_staff_fk'
      AND conrelid = 'bookings'::regclass
  ) THEN
    ALTER TABLE bookings
      ADD CONSTRAINT bookings_assigned_staff_fk
      FOREIGN KEY (assigned_staff_id) REFERENCES staff_accounts(id) ON DELETE SET NULL;
  END IF;
END $$;

CREATE INDEX IF NOT EXISTS bookings_date_staff_status_idx
  ON bookings (appointment_date, staff_status);
CREATE INDEX IF NOT EXISTS bookings_assigned_staff_idx
  ON bookings (assigned_staff_id);

-- ── Manual payments, discounts and refunds (v1: CASH, CARD, UPI) ────────────

CREATE TABLE IF NOT EXISTS payments (
  id TEXT PRIMARY KEY,
  booking_id TEXT NOT NULL REFERENCES bookings(id) ON DELETE CASCADE,
  amount NUMERIC(10, 2) NOT NULL CHECK (amount > 0),
  mode TEXT NOT NULL CHECK (mode IN ('CASH', 'CARD', 'UPI')),
  reference TEXT,
  status TEXT NOT NULL DEFAULT 'RECORDED'
    CHECK (status IN ('RECORDED', 'PARTIALLY_REFUNDED', 'REFUNDED')),
  recorded_by TEXT NOT NULL REFERENCES staff_accounts(id),
  device_id TEXT REFERENCES devices(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS refunds (
  id TEXT PRIMARY KEY,
  payment_id TEXT NOT NULL REFERENCES payments(id) ON DELETE CASCADE,
  amount NUMERIC(10, 2) NOT NULL CHECK (amount > 0),
  reason TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'COMPLETED'
    CHECK (status IN ('COMPLETED', 'REJECTED')),
  requested_by TEXT NOT NULL REFERENCES staff_accounts(id),
  approved_by TEXT NOT NULL REFERENCES staff_accounts(id),
  device_id TEXT REFERENCES devices(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS booking_discounts (
  id TEXT PRIMARY KEY,
  booking_id TEXT NOT NULL REFERENCES bookings(id) ON DELETE CASCADE,
  amount NUMERIC(10, 2) NOT NULL CHECK (amount > 0),
  reason TEXT NOT NULL,
  applied_by TEXT NOT NULL REFERENCES staff_accounts(id),
  device_id TEXT REFERENCES devices(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS payments_booking_idx ON payments (booking_id);
CREATE INDEX IF NOT EXISTS refunds_payment_idx ON refunds (payment_id);
CREATE INDEX IF NOT EXISTS booking_discounts_booking_idx ON booking_discounts (booking_id);
