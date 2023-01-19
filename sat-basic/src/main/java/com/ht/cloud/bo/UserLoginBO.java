package com.ht.cloud.bo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotBlank;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserLoginBO {

    @NotBlank(message = "手机号必填")
    private String mobile;

    @NotBlank(message = "验证码必填")
    private String smsCode;

}
