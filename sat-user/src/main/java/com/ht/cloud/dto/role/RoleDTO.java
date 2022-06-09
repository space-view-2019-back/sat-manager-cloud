 package com.ht.cloud.dto.role;

import javax.validation.constraints.NotBlank;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class RoleDTO {
     

     /**
      * 主键-int8雪花算法
      */
     private Long id;

     /**
      * 角色名称
      */
     @NotBlank(message = "角色名称不能为空")
     private String name;

     /**
      * 角色描
      */
     @NotBlank(message = "角色描述不能为空")
     private String description;
     
}
