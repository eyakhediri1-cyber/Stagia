-- V5: Add Teacher, JuryMember tables and jury references to internship_records
DO $$
BEGIN
    -- Create teachers table
    IF to_regclass('public.teachers') IS NULL THEN
        CREATE TABLE teachers (
            id BIGSERIAL PRIMARY KEY,
            user_id BIGINT NOT NULL UNIQUE,
            department VARCHAR(255),
            specialization VARCHAR(255),
            phone VARCHAR(255),
            office_location VARCHAR(255),
            CONSTRAINT fk_teachers_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
        );
        CREATE INDEX IF NOT EXISTS idx_teachers_user ON teachers(user_id);
    END IF;

    -- Create jury_members table
    IF to_regclass('public.jury_members') IS NULL THEN
        CREATE TABLE jury_members (
            id BIGSERIAL PRIMARY KEY,
            internship_record_id BIGINT NOT NULL,
            teacher_id BIGINT NOT NULL,
            role VARCHAR(20) NOT NULL,
            CONSTRAINT fk_jury_members_record FOREIGN KEY (internship_record_id) REFERENCES internship_records(id) ON DELETE CASCADE,
            CONSTRAINT fk_jury_members_teacher FOREIGN KEY (teacher_id) REFERENCES teachers(id) ON DELETE CASCADE,
            CONSTRAINT uk_jury_member_record_role UNIQUE (internship_record_id, role)
        );
        CREATE INDEX IF NOT EXISTS idx_jury_members_record ON jury_members(internship_record_id);
        CREATE INDEX IF NOT EXISTS idx_jury_members_teacher ON jury_members(teacher_id);
    END IF;

    -- Add jury member references to internship_records
    IF to_regclass('public.internship_records') IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'internship_records' AND column_name = 'jury_president_id') THEN
            ALTER TABLE internship_records ADD COLUMN jury_president_id BIGINT;
        END IF;
        IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'internship_records' AND column_name = 'jury_reporter_id') THEN
            ALTER TABLE internship_records ADD COLUMN jury_reporter_id BIGINT;
        END IF;

        -- Add foreign key constraints
        IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_internship_records_jury_president') THEN
            ALTER TABLE internship_records
                ADD CONSTRAINT fk_internship_records_jury_president
                FOREIGN KEY (jury_president_id) REFERENCES jury_members(id) ON DELETE SET NULL;
        END IF;
        IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_internship_records_jury_reporter') THEN
            ALTER TABLE internship_records
                ADD CONSTRAINT fk_internship_records_jury_reporter
                FOREIGN KEY (jury_reporter_id) REFERENCES jury_members(id) ON DELETE SET NULL;
        END IF;
    END IF;
END $$;