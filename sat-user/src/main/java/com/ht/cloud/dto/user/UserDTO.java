 package com.ht.cloud.dto.user;

import javax.validation.constraints.NotBlank;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserDTO {
     

     /**
      * 主键-int8雪花算法
      */
     private Long id;

     /**
      * 用户账号
      */
     @NotBlank(message = "账号不能为空")
     private String username;

     /**
      * 用户姓名
      */
     @NotBlank(message = "昵称不能为空")
     private String nickname;

     /**
      * 用户密码
      */
     private String password;

     /**
      * 用户手机号
      */
     @NotBlank(message = "手机号不能为空")
     private String mobile;

     /**
      * 用户头像URL
      */
     private String avatar;


     /**
      * 用户邮箱
      */
     private String email;

     /**
      * 用户座机
      */
     private String telephone;
     
     /**
      * 用户职位
      */
     @NotBlank(message = "职位不能为空")
     private String position;

     /**
      * 部门
      */
     @NotBlank(message = "部门不能为空")
     private String department;

}
