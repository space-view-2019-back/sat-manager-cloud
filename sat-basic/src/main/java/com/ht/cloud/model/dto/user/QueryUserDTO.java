package com.ht.cloud.model.dto.user;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ht.cloud.model.entity.SUser;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class QueryUserDTO extends Page<SUser> {

    /**
     *
     */
    private static final long serialVersionUID = 1L;

    /**
     * 用户账号
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String nickname;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private Integer status;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private List<Long> roleIds;

}
