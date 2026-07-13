ALTER TABLE attendance_records ADD COLUMN leave_type VARCHAR(20);

ALTER TABLE attendance_records ADD COLUMN leave_unit VARCHAR(10);

ALTER TABLE attendance_records ALTER COLUMN clock_in DROP NOT NULL;

ALTER TABLE attendance_records ADD CONSTRAINT chk_leave_type
    CHECK (leave_type IS NULL OR leave_type IN ('ANNUAL_PAID', 'CONDOLENCE', 'SICK', 'REFRESH'));

ALTER TABLE attendance_records ADD CONSTRAINT chk_leave_unit
    CHECK (leave_unit IS NULL OR leave_unit IN ('FULL_DAY', 'AM_HALF', 'PM_HALF'));

ALTER TABLE attendance_records ADD CONSTRAINT chk_clock_or_leave
    CHECK (leave_type IS NOT NULL OR clock_in IS NOT NULL);
