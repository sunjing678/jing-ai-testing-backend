package com.shun.testing.constant;

/**
 * 用户常量
 *
 * @author shunjing
 * @from shunjing
 */
public interface UserConstant {

    /**
     * 用户登录态键
     */
    String USER_LOGIN_STATE = "user_login";

    //  region 权限

    /**
     * 默认角色
     */
    String DEFAULT_ROLE = "user";

    /**
     * 管理员角色
     */
    String ADMIN_ROLE = "admin";

    /**
     * 被封号
     */
    String BAN_ROLE = "ban";

    /**
     * 验证码 redis key
     */
    String CAPTCHA_CODE_USER_KEY = "captcha_codes:user:";

    /**
     * todo 用户默认头像路径-可替换
     */
    String DEFAULT_AVATAR = "https://ai-testing-1327880472.cos.ap-guangzhou.myqcloud.com/user_avatar/0/default.jpg";
    // endregion
}
