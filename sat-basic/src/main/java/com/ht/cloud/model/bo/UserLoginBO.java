package com.ht.cloud.model.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserLoginBO {

    @NotBlank(message = "手机号必填")
    private String mobile;

    @NotBlank(message = "验证码必填")
    private String smsCode;

}
