CREATE DATABASE IF NOT EXISTS clinic DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  USE clinic;

CREATE TABLE `user` (
                        `id`          BIGINT AUTO_INCREMENT PRIMARY KEY,
                        `phone`       VARCHAR(20)  NOT NULL UNIQUE COMMENT '手机号',
                        `password`    VARCHAR(255) NOT NULL COMMENT 'BCrypt密文',
                        `name`        VARCHAR(50)  NOT NULL COMMENT '姓名',
                        `role`        VARCHAR(20)  NOT NULL DEFAULT 'DOCTOR' COMMENT 'DOCTOR/PHARMACIST/ADMIN',
                        `created_at`  DATETIME DEFAULT CURRENT_TIMESTAMP,
                        `updated_at`  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '系统用户';
CREATE TABLE `patient` (
                           `id`          BIGINT AUTO_INCREMENT PRIMARY KEY,
                           `name`        VARCHAR(50) NOT NULL COMMENT '姓名',
                           `gender`      TINYINT     COMMENT '0=女 1=男',
                           `age`         INT         COMMENT '年龄',
                           `phone`       VARCHAR(20) COMMENT '联系电话',
                           `address`     VARCHAR(255) COMMENT '地址',
                           `deleted`     TINYINT DEFAULT 0 COMMENT '逻辑删除 0=未删 1=已删',
                           `created_at`  DATETIME DEFAULT CURRENT_TIMESTAMP,
                           `updated_at`  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '患者';

CREATE TABLE `admission_log` (
                                 `id`               BIGINT AUTO_INCREMENT PRIMARY KEY,
                                 `patient_id`       BIGINT NOT NULL COMMENT '患者ID',
                                 `doctor_id`        BIGINT NOT NULL COMMENT '医生ID',
                                 `chief_complaint`  VARCHAR(500) COMMENT '主诉',
                                 `visit_time`       DATETIME COMMENT '就诊时间',
                                 `created_at`       DATETIME DEFAULT CURRENT_TIMESTAMP,
                                 `updated_at`       DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '接诊记录';

CREATE TABLE `drug` (
                        `id`             BIGINT AUTO_INCREMENT PRIMARY KEY,
                        `name`           VARCHAR(100) NOT NULL COMMENT '药品名称',
                        `specification`  VARCHAR(100) COMMENT '规格',
                        `unit`           VARCHAR(20) COMMENT '单位',
                        `manufacturer`   VARCHAR(100) COMMENT '生产厂家',
                        `created_at`     DATETIME DEFAULT CURRENT_TIMESTAMP,
                        `updated_at`     DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '药品目录';

CREATE TABLE `dossier` (
                           `id`            BIGINT AUTO_INCREMENT PRIMARY KEY,
                           `admission_id`  BIGINT NOT NULL COMMENT '接诊ID',
                           `patient_id`    BIGINT NOT NULL COMMENT '患者ID',
                           `diagnosis`     TEXT COMMENT '诊断结果',
                           `treatment`     TEXT COMMENT '处理意见',
                           `deleted`       TINYINT DEFAULT 0 COMMENT '逻辑删除',
                           `created_at`    DATETIME DEFAULT CURRENT_TIMESTAMP,
                           `updated_at`    DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '电子病历';
CREATE TABLE `stock_batch` (
                               `id`          BIGINT AUTO_INCREMENT PRIMARY KEY,
                               `drug_id`     BIGINT NOT NULL COMMENT '药品ID',
                               `batch_no`    VARCHAR(50) NOT NULL COMMENT '批号',
                               `quantity`    INT NOT NULL COMMENT '库存数量',
                               `expire_date` DATE COMMENT '有效期',
                               `created_at`  DATETIME DEFAULT CURRENT_TIMESTAMP,
                               `updated_at`  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '药品库存批次';
CREATE TABLE `pay_record` (
                              `id`              BIGINT AUTO_INCREMENT PRIMARY KEY,
                              `prescription_id` BIGINT NOT NULL COMMENT '处方ID',
                              `amount`          DECIMAL(10,2) NOT NULL COMMENT '金额',
                              `pay_method`      VARCHAR(20) NOT NULL COMMENT 'CASH/WECHAT/ALIPAY',
                              `status`          VARCHAR(20) DEFAULT 'PAID' COMMENT 'PAID/REFUNDED',
                              `created_at`      DATETIME DEFAULT CURRENT_TIMESTAMP,
                              `updated_at`      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '收费记录';
CREATE TABLE `prescription` (
                                `id`            BIGINT AUTO_INCREMENT PRIMARY KEY,
                                `admission_id`  BIGINT NOT NULL COMMENT '接诊ID',
                                `dossier_id`    BIGINT NOT NULL COMMENT '病历ID',
                                `doctor_id`     BIGINT NOT NULL COMMENT '医生ID',
                                `status`        VARCHAR(20) DEFAULT 'PENDING' COMMENT 'PENDING/DISPENSED',
                                `created_at`    DATETIME DEFAULT CURRENT_TIMESTAMP,
                                `updated_at`    DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '处方';

CREATE TABLE `prescription_drug` (
                                     `id`              BIGINT AUTO_INCREMENT PRIMARY KEY,
                                     `prescription_id` BIGINT NOT NULL COMMENT '处方ID',
                                     `drug_id`         BIGINT NOT NULL COMMENT '药品ID',
                                     `dosage`          DECIMAL(10,2) COMMENT '单次剂量',
                                     `frequency`       VARCHAR(50) COMMENT '频次(eg. tid)',
                                     `days`            INT COMMENT '天数',
                                     `created_at`      DATETIME DEFAULT CURRENT_TIMESTAMP
) COMMENT '处方药品明细';
CREATE TABLE `report_daily` (
                                `id`              BIGINT AUTO_INCREMENT PRIMARY KEY,
                                `report_date`     DATE COMMENT '统计日期',
                                `total_revenue`   DECIMAL(10,2) COMMENT '当日营收',
                                `admission_count` INT COMMENT '当日接诊数',
                                `created_at`      DATETIME DEFAULT CURRENT_TIMESTAMP
) COMMENT '每日经营统计';


