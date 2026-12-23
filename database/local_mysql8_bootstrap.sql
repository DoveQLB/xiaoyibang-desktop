CREATE DATABASE IF NOT EXISTS xiaoyibang
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'campus'@'%'
  IDENTIFIED WITH mysql_native_password BY 'CampusLoop_Dev_2026!';
ALTER USER 'campus'@'%'
  IDENTIFIED WITH mysql_native_password BY 'CampusLoop_Dev_2026!';
GRANT ALL PRIVILEGES ON xiaoyibang.* TO 'campus'@'%';

CREATE USER IF NOT EXISTS 'xiaoyibang'@'%'
  IDENTIFIED WITH mysql_native_password BY 'XybApp_Local_2026!';
ALTER USER 'xiaoyibang'@'%'
  IDENTIFIED WITH mysql_native_password BY 'XybApp_Local_2026!';
GRANT ALL PRIVILEGES ON xiaoyibang.* TO 'xiaoyibang'@'%';

ALTER USER 'root'@'localhost' IDENTIFIED WITH mysql_native_password BY 'XybRoot_Local_2026!';
FLUSH PRIVILEGES;
