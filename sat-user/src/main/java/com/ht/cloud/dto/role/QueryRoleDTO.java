package com.ht.cloud.dto.role;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ht.cloud.entity.SRoleTemplate;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper=false)
public class QueryRoleDTO extends Page<SRoleTemplate> {

    /**
     *
     */
    private static final long serialVersionUID = 1L;
    
    /**
     * 角色名称
     */
    @JsonProperty( access = JsonProperty.Access.WRITE_ONLY)
    private String name;

}
