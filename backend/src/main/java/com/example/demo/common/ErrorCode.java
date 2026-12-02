package com.example.demo.common;

import org.springframework.http.HttpStatus;

/**
 * 业务错误码：4/5 位数字，按域分段，0 表示成功。
 * code 与 HTTP 状态码分离：code 用于前端/调用方判断具体业务场景，HTTP 状态码保留传输语义。
 */
public enum ErrorCode {

    // ===== 通用参数 10xxx =====
    PARAM_INVALID(10000, HttpStatus.BAD_REQUEST, "参数不合法"),
    REQUEST_BODY_EMPTY(10001, HttpStatus.BAD_REQUEST, "请求体不能为空"),
    VALUE_NOT_ALLOWED(10002, HttpStatus.BAD_REQUEST, "取值不合法"),
    TEXT_TOO_LONG(10003, HttpStatus.BAD_REQUEST, "文本长度超出限制"),
    DATE_FORMAT_INVALID(10004, HttpStatus.BAD_REQUEST, "日期格式不正确"),
    PAGE_TOO_LARGE(10005, HttpStatus.BAD_REQUEST, "页码过大"),
    REQUEST_BODY_INVALID(10006, HttpStatus.BAD_REQUEST, "请求体格式不正确"),

    // ===== 登录与账号状态 11xxx =====
    NOT_LOGGED_IN(11000, HttpStatus.UNAUTHORIZED, "未登录或登录已过期"),
    FORBIDDEN(11001, HttpStatus.FORBIDDEN, "需要管理员权限"),
    BAD_CREDENTIALS(11002, HttpStatus.BAD_REQUEST, "用户名或密码不正确"),
    ACCOUNT_DISABLED(11003, HttpStatus.BAD_REQUEST, "账号已被停用，请联系管理员"),
    ACCOUNT_PENDING(11004, HttpStatus.BAD_REQUEST, "账号正在审核中，请等待管理员通过后再登录"),
    ACCOUNT_REJECTED(11005, HttpStatus.BAD_REQUEST, "注册申请未通过审核，请联系管理员"),
    PASSWORD_INVALID(11006, HttpStatus.BAD_REQUEST, "密码不符合要求"),
    CURRENT_PASSWORD_INVALID(11007, HttpStatus.BAD_REQUEST, "当前密码不正确"),
    DUPLICATE_USERNAME(11008, HttpStatus.BAD_REQUEST, "注册失败，请更换用户名或稍后重试"),
    RATE_LIMITED(11009, HttpStatus.TOO_MANY_REQUESTS, "操作过于频繁，请稍后再试"),
    ADMIN_REQUIRED(11010, HttpStatus.BAD_REQUEST, "需要管理员权限"),

    // ===== 后台账号管理 12xxx =====
    ACCOUNT_NOT_FOUND(12000, HttpStatus.BAD_REQUEST, "账号不存在"),
    CANNOT_DISABLE_SELF(12001, HttpStatus.BAD_REQUEST, "不能停用当前登录账号"),
    LAST_ADMIN(12002, HttpStatus.BAD_REQUEST, "不能停用最后一个管理员"),
    ADMIN_REVIEW_NOT_REQUIRED(12003, HttpStatus.BAD_REQUEST, "管理员账号无需审核"),
    NOT_PENDING_REVIEW(12004, HttpStatus.BAD_REQUEST, "该账号当前不是待审核状态"),

    // ===== 任务 20xxx =====
    TASK_NOT_FOUND(20000, HttpStatus.BAD_REQUEST, "任务不存在"),
    TASK_NAME_REQUIRED(20001, HttpStatus.BAD_REQUEST, "任务名称不能为空"),
    PLAN_REFERENCE_NOT_FOUND(20002, HttpStatus.BAD_REQUEST, "关联计划不存在"),
    POSTPONE_DATE_INVALID(20003, HttpStatus.BAD_REQUEST, "顺延日期格式应为 yyyy-MM-dd"),

    // ===== 计划 21xxx =====
    PLAN_NOT_FOUND(21000, HttpStatus.BAD_REQUEST, "计划不存在"),
    PLAN_TITLE_REQUIRED(21001, HttpStatus.BAD_REQUEST, "计划标题不能为空"),
    WEEKLY_HOURS_NEGATIVE(21002, HttpStatus.BAD_REQUEST, "每周投入小时不能为负数"),

    // ===== 习惯 22xxx =====
    HABIT_NOT_FOUND(22000, HttpStatus.BAD_REQUEST, "习惯不存在"),
    HABIT_NAME_REQUIRED(22001, HttpStatus.BAD_REQUEST, "习惯名称不能为空"),
    HABIT_VALUE_NEGATIVE(22002, HttpStatus.BAD_REQUEST, "习惯目标值不能为负数"),
    HABIT_FREQUENCY_INVALID(22003, HttpStatus.BAD_REQUEST, "习惯频率配置不合法"),

    // ===== 资料 23xxx =====
    RESOURCE_NOT_FOUND(23000, HttpStatus.BAD_REQUEST, "资料不存在"),
    RESOURCE_TITLE_REQUIRED(23001, HttpStatus.BAD_REQUEST, "资料标题不能为空"),
    RESOURCE_URL_INVALID(23002, HttpStatus.BAD_REQUEST, "资料链接仅支持 http / https 网址"),

    // ===== 复盘 24xxx =====
    REVIEW_NOT_FOUND(24000, HttpStatus.BAD_REQUEST, "复盘不存在"),
    REVIEW_PERIOD_CONFLICT(24001, HttpStatus.BAD_REQUEST, "该周期已有复盘，请直接编辑已有记录"),
    REVIEW_TYPE_REQUIRED(24002, HttpStatus.BAD_REQUEST, "复盘类型不能为空"),

    // ===== 分享 25xxx =====
    SHARE_NOT_FOUND(25000, HttpStatus.BAD_REQUEST, "分享不存在"),
    SHARE_LINK_INVALID(25001, HttpStatus.BAD_REQUEST, "分享已关闭或不存在"),
    SHARE_PLAN_INVALID(25002, HttpStatus.BAD_REQUEST, "学习计划不可分享"),
    SHARE_RECORD_INVALID(25003, HttpStatus.BAD_REQUEST, "学习记录不可分享"),
    SHARE_MONTH_EMPTY(25004, HttpStatus.BAD_REQUEST, "该月份还没有已完成的学习记录"),
    SHARE_MONTH_FORMAT_INVALID(25005, HttpStatus.BAD_REQUEST, "月份格式应为 yyyy-MM"),

    // ===== 广场帖子与评论 26xxx =====
    POST_NOT_FOUND(26000, HttpStatus.BAD_REQUEST, "帖子不存在或已下架"),
    POST_CONTENT_REQUIRED(26001, HttpStatus.BAD_REQUEST, "帖子文字不能为空"),
    POST_CONTENT_TOO_LONG(26002, HttpStatus.BAD_REQUEST, "帖子文字不能超过 2000 个字符"),
    POST_IMAGE_LIMIT(26003, HttpStatus.BAD_REQUEST, "最多只能上传 9 张图片"),
    POST_DELETE_FORBIDDEN(26004, HttpStatus.BAD_REQUEST, "只能删除自己的帖子"),
    COMMENT_NOT_FOUND(26005, HttpStatus.BAD_REQUEST, "评论不存在"),
    COMMENT_CONTENT_REQUIRED(26006, HttpStatus.BAD_REQUEST, "评论内容不能为空"),
    COMMENT_CONTENT_TOO_LONG(26007, HttpStatus.BAD_REQUEST, "评论不能超过 500 个字符"),
    COMMENT_DELETE_FORBIDDEN(26008, HttpStatus.BAD_REQUEST, "只能删除自己的评论或自己帖子下的评论"),
    POST_STUDY_STATUS_INVALID(26009, HttpStatus.BAD_REQUEST, "学习状态不合法"),
    POST_ACCOUNT_DISABLED(26010, HttpStatus.BAD_REQUEST, "账号已停用，不能发帖或评论"),

    // ===== 图片上传 27xxx =====
    IMAGE_INVALID(27000, HttpStatus.BAD_REQUEST, "图片不能为空"),
    IMAGE_TOO_LARGE(27001, HttpStatus.BAD_REQUEST, "单张图片不能超过 5MB"),
    IMAGE_TYPE_INVALID(27002, HttpStatus.BAD_REQUEST, "仅支持 jpg、png、webp 图片"),
    IMAGE_NAME_INVALID(27003, HttpStatus.BAD_REQUEST, "图片文件名不合法"),
    IMAGE_NOT_FOUND(27004, HttpStatus.BAD_REQUEST, "图片不存在"),
    IMAGE_SAVE_FAILED(27005, HttpStatus.INTERNAL_SERVER_ERROR, "图片保存失败，请稍后重试"),

    // ===== HTTP 路由与传输 30xxx =====
    PATH_NOT_FOUND(30000, HttpStatus.NOT_FOUND, "请求的路径不存在"),
    METHOD_NOT_ALLOWED(30001, HttpStatus.METHOD_NOT_ALLOWED, "请求方法不支持"),
    MEDIA_TYPE_NOT_SUPPORTED(30002, HttpStatus.UNSUPPORTED_MEDIA_TYPE, "请求 Content-Type 不支持"),
    PAYLOAD_TOO_LARGE(30003, HttpStatus.PAYLOAD_TOO_LARGE, "上传文件过大"),

    // ===== 系统 50xxx =====
    INTERNAL_ERROR(50000, HttpStatus.INTERNAL_SERVER_ERROR, "服务器开小差了，请稍后重试");

    private final int code;
    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(int code, HttpStatus status, String defaultMessage) {
        this.code = code;
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public int code() {
        return code;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
