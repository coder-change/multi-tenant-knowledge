package com.example.knowledge.entity;

/**
 * 角色码枚举（RBAC）
 */
public enum Role {
    /** 平台管理员：跨租户运营 */
    PLATFORM_ADMIN,
    /** 租户管理员：租户内全部权限 */
    ADMIN,
    /** 编辑者：文档上传/管理 */
    EDITOR,
    /** 普通用户：只读 + 问答 */
    USER,
    /** 访客 */
    GUEST
}
