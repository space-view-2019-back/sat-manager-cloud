package com.ht.cloud.service.impl;

import com.ht.cloud.bo.SecurityUser;
import com.ht.cloud.constant.AuthMessageConstant;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.service.UserFeignService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AccountExpiredException;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-16
 **/

@Service
public class UserServiceImpl implements UserDetailsService {

    @Autowired
    private UserFeignService userService;

    @Override
    public UserDetails loadUserByUsername(String username) {
        SUser user = userService.loadUserByUsername(username);
        if (user == null) {
            throw new UsernameNotFoundException(AuthMessageConstant.USERNAME_PASSWORD_ERROR);
        }

        SecurityUser securityUser = new SecurityUser(user);
        if (!securityUser.isEnabled()) {
            throw new DisabledException(AuthMessageConstant.ACCOUNT_DISABLED);
        } else if (!securityUser.isAccountNonLocked()) {
            throw new LockedException(AuthMessageConstant.ACCOUNT_LOCKED);
        } else if (!securityUser.isAccountNonExpired()) {
            throw new AccountExpiredException(AuthMessageConstant.ACCOUNT_EXPIRED);
        } else if (!securityUser.isCredentialsNonExpired()) {
            throw new CredentialsExpiredException(AuthMessageConstant.CREDENTIALS_EXPIRED);
        }
        return securityUser;
    }
}
