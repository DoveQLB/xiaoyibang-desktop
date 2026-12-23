CREATE DATABASE IF NOT EXISTS xiaoyibang
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'xiaoyibang'@'%'
  IDENTIFIED WITH caching_sha2_password BY 'XybApp_Local_2026!';
ALTER USER 'xiaoyibang'@'%'
  IDENTIFIED WITH caching_sha2_password BY 'XybApp_Local_2026!';

GRANT ALL PRIVILEGES ON xiaoyibang.* TO 'xiaoyibang'@'%';
FLUSH PRIVILEGES;

ALTER USER 'root'@'localhost' IDENTIFIED BY 'XybRoot_Local_2026!';
FLUSH PRIVILEGES;
