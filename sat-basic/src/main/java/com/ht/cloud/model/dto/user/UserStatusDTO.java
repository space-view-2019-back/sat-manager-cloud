package com.ht.cloud.model.dto.user;

import com.ht.cloud.model.enums.UserStatusEnum;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserStatusDTO {


    /**
     * 用户ID
     */
    @NotNull(message = "用户ID不能为空")
    private Long userId;

    /**
     * 用户状态
     */
    @NotNull(message = "状态不能为空")
    private UserStatusEnum status;

}
