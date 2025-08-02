package com.shun.testing.utils;

import com.shun.testing.model.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static com.shun.testing.constant.UserConstant.USER_LOGIN_STATE;

public class SessionUtils {
    public static User getCurrentUser() {
        HttpServletRequest request = ((ServletRequestAttributes) RequestContextHolder
                .getRequestAttributes())
                .getRequest();

        // 从 Session 中获取用户 ID (根据实际存储结构调整)
        User user = (User)request.getSession().getAttribute(USER_LOGIN_STATE);

        if (user == null) {
            throw new SecurityException("用户未登录");
        }
        return user;
    }
}
