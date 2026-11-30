#!/bin/sh
set -eu

create_database() {
  db_name="$1"
  db_user="$2"
  db_password="$3"
  mysql --protocol=socket -uroot -p"$MYSQL_ROOT_PASSWORD" <<SQL
CREATE DATABASE IF NOT EXISTS \`$db_name\` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS '$db_user'@'%' IDENTIFIED BY '$db_password';
GRANT ALL PRIVILEGES ON \`$db_name\`.* TO '$db_user'@'%';
SQL
}

create_database farm_db "$FARM_DB_USER" "$FARM_DB_PASSWORD"
create_database environment_db "$ENVIRONMENT_DB_USER" "$ENVIRONMENT_DB_PASSWORD"
create_database crop_db "$CROP_DB_USER" "$CROP_DB_PASSWORD"
create_database water_estimate_db "$WATER_ESTIMATE_DB_USER" "$WATER_ESTIMATE_DB_PASSWORD"
create_database supply_db "$SUPPLY_DB_USER" "$SUPPLY_DB_PASSWORD"
create_database journal_db "$JOURNAL_DB_USER" "$JOURNAL_DB_PASSWORD"
