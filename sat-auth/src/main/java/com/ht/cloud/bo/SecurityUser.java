package com.ht.cloud.bo;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.UserStatusEnum;
import lombok.Data;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.ArrayList;
import java.util.Collection;

/**
 * @program: sat-manager-cloud
 * @description: 登入用户信息
 * @author: JiachengLai
 * @create: 2021-04-16
 **/
@Data
public class SecurityUser implements UserDetails {

    /**
     * ID
     */
    private Long id;
    /**
     * 用户名
     */
    private String username;
    /**
     * 用户密码
     */
    private String password;
    /**
     * 用户状态
     */
    private Boolean enabled;
    /**
     * 权限数据
     */
    private Collection<SimpleGrantedAuthority> authorities;

    public SecurityUser() {
    }

    public SecurityUser(SUser user) {
        this.setId(user.getId());
        this.setUsername(user.getUsername());
        this.setPassword(user.getPassword());
        this.setEnabled(user.getStatus().equals(UserStatusEnum.ENABLED.getStatus()));
        if (CollectionUtil.isNotEmpty(user.getRoleList())) {
            authorities = new ArrayList<>();
            user.getRoleIdList().forEach(roleId -> {
                authorities.add(new SimpleGrantedAuthority(String.valueOf(roleId)));
            });
        }
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return this.authorities;
    }

    @Override
    public String getPassword() {
        return this.password;
    }

    @Override
    public String getUsername() {
        return this.username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return this.enabled;
    }

}
