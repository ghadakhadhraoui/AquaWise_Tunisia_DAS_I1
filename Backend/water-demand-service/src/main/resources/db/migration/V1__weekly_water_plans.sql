CREATE TABLE water_plan (
    plan_id CHAR(36) PRIMARY KEY,
    owner_sub VARBINARY(1020) NOT NULL,
    planting_id CHAR(36) NOT NULL,
    start_date DATE NOT NULL,
    latest_revision INT NOT NULL,
    CONSTRAINT uq_water_plan_identity UNIQUE (owner_sub, planting_id, start_date),
    CONSTRAINT chk_latest_revision CHECK (latest_revision >= 0)
);

CREATE TABLE week_estimate (
    id CHAR(36) PRIMARY KEY,
    plan_id CHAR(36) NOT NULL,
    revision INT NOT NULL,
    plot_id CHAR(36) NOT NULL,
    farm_id CHAR(36) NOT NULL,
    end_date DATE NOT NULL,
    area_m2 DECIMAL(65,30) NOT NULL,
    efficiency_fraction DECIMAL(65,30),
    crop_code VARCHAR(100) NOT NULL,
    crop_profile_version INT NOT NULL,
    weather_provider VARCHAR(255) NOT NULL,
    weather_fetched_at DATETIME(6) NOT NULL,
    weather_stale BOOLEAN NOT NULL,
    method_version VARCHAR(50) NOT NULL,
    published BOOLEAN NOT NULL DEFAULT FALSE,
    demo_data BOOLEAN NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_week_plan FOREIGN KEY (plan_id) REFERENCES water_plan(plan_id),
    CONSTRAINT uq_week_plan_revision UNIQUE (plan_id, revision),
    CONSTRAINT chk_week_revision CHECK (revision > 0),
    CONSTRAINT chk_week_area CHECK (area_m2 > 0),
    CONSTRAINT chk_week_efficiency CHECK (efficiency_fraction > 0 AND efficiency_fraction <= 1),
    CONSTRAINT chk_crop_profile_version CHECK (crop_profile_version > 0)
);

CREATE TABLE daily_estimate (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    week_id CHAR(36) NOT NULL,
    estimate_date DATE NOT NULL,
    et0_mm DECIMAL(65,30) NOT NULL,
    kc DECIMAL(65,30) NOT NULL,
    rain_mm DECIMAL(65,30) NOT NULL,
    etc_mm DECIMAL(65,30) NOT NULL,
    crop_use_m3 DECIMAL(65,30) NOT NULL,
    gross_m3 DECIMAL(65,30),
    CONSTRAINT fk_daily_week FOREIGN KEY (week_id) REFERENCES week_estimate(id),
    CONSTRAINT uq_daily_week_date UNIQUE (week_id, estimate_date),
    CONSTRAINT chk_daily_quantities CHECK (
        et0_mm >= 0 AND kc >= 0 AND rain_mm >= 0 AND etc_mm >= 0 AND crop_use_m3 >= 0 AND gross_m3 >= 0
    )
);
