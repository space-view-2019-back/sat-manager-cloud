package com.ht.cloud.utils;

import com.ht.cloud.entity.SUser;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpSession;
/**
 * 保存和获取当前用户的工具类
 */
public class UserContext {
        private static final String CURRENT_USER_IN_SESSION = "logininfo";
        /**
         * 得到session
         */
        private static HttpSession getSession(){
            //通过获取session的方式通过RequestContextHolder
            return ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest().getSession();
        }
        /**
         * 设置当前用户到session中
         */
        public static void putCurrebtUser(SUser currentUser) {
            getSession().setAttribute(CURRENT_USER_IN_SESSION,currentUser);
        }
        /**
         * 获取当前用户
         */
        public static SUser getCurreentUser() {
            return (SUser) getSession().getAttribute(CURRENT_USER_IN_SESSION);
        }
}
