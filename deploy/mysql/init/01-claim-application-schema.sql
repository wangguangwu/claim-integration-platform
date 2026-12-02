-- ============================================================
-- 理赔申请系统
-- Database: MySQL 8.0
-- Engine: InnoDB
-- Charset: utf8mb4
-- ============================================================


-- 1. 理赔申请主表
CREATE TABLE `claim_application` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',

    `sign_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '全平台唯一签收号',
    `tenant_code` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '租户编码',
    `tenant_biz_no` VARCHAR(128) COLLATE utf8mb4_bin NOT NULL COMMENT '租户外部申请号',

    `current_process_batch_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '当前受理批次号',

    `policy_status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '保单校验状态',
    `image_status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '影像处理状态',
    `acceptance_status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '当前批次整体受理结果',
    `audit_submit_status` VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '审核提交状态',
    `status` VARCHAR(32) NOT NULL DEFAULT 'PROCESSING' COMMENT '申请生命周期主状态',

    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

    PRIMARY KEY (`id`),

    UNIQUE KEY `uk_sign_no` (`sign_no`),
    UNIQUE KEY `uk_tenant_biz_no` (`tenant_code`, `tenant_biz_no`),

    KEY `idx_tenant_status` (`tenant_code`, `status`),
    KEY `idx_created_at` (`created_at`)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='理赔申请主表';


-- 2. 理赔申请版本表
CREATE TABLE `claim_application_version` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',

    `sign_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '申请签收号',
    `process_batch_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '受理批次号',
    `version_no` INT UNSIGNED NOT NULL COMMENT '申请版本号',

    `application_data` JSON NOT NULL COMMENT '完整申请数据快照',

    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',

    PRIMARY KEY (`id`),

    UNIQUE KEY `uk_sign_batch` (`sign_no`, `process_batch_no`),
    UNIQUE KEY `uk_sign_version` (`sign_no`, `version_no`)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='理赔申请版本表';


-- 3. 理赔申请材料表
CREATE TABLE `claim_material` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',

    `sign_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '申请签收号',
    `process_batch_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '受理批次号',

    `material_type` VARCHAR(64) NOT NULL COMMENT '材料类型',
    `material_url` VARCHAR(1024) NOT NULL COMMENT '材料存储地址',

    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',

    PRIMARY KEY (`id`),

    KEY `idx_sign_batch` (`sign_no`, `process_batch_no`),
    KEY `idx_sign_batch_type` (`sign_no`, `process_batch_no`, `material_type`)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='理赔申请材料表';


-- 4. 理赔问题件表
CREATE TABLE `claim_issue` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',

    `issue_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '全局唯一问题件编号',
    `sign_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '申请签收号',

    `issue_status` VARCHAR(32) NOT NULL DEFAULT 'OPEN' COMMENT '问题件状态',
    `issue_data` JSON NOT NULL COMMENT '问题件详细信息',

    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

    PRIMARY KEY (`id`),

    UNIQUE KEY `uk_issue_no` (`issue_no`),
    KEY `idx_sign_no` (`sign_no`)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='理赔问题件表';


-- 5. 理赔申请与案件关联表
CREATE TABLE `claim_case_relation` (
    `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',

    `sign_no` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '申请签收号',
    `case_id` VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '内部审核案件编号',

    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',

    PRIMARY KEY (`id`),

    UNIQUE KEY `uk_case_id` (`case_id`),
    KEY `idx_sign_no` (`sign_no`)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='理赔申请与案件关联表';
