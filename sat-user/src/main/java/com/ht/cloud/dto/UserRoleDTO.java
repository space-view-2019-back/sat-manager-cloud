 package com.ht.cloud.dto;

import java.util.List;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserRoleDTO {
     

     /**
      * 用户账号
      */
     @NotNull(message = "用户ID不能为空")
     private Long userId;
     
     
     /**
      * 角色列表
      */
     @NotEmpty(message = "角色列表不能为空")
     private List<String> roleList;

   
}
