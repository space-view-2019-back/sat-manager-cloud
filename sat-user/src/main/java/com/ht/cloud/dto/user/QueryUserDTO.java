package com.ht.cloud.dto.user;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ht.cloud.entity.SUser;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper=false)
public class QueryUserDTO extends Page<SUser> {

    /**
     *
     */
    private static final long serialVersionUID = 1L;
    
    /**
     * 用户账号
     */
    @JsonProperty( access = JsonProperty.Access.WRITE_ONLY)
    private String username;
    
    @JsonProperty( access = JsonProperty.Access.WRITE_ONLY)
    private  Integer status;

}
