package com.ht.cloud.dto;

import com.ht.cloud.utils.StrUtil;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InstructionUpdateInfoDTO {

    private String addUser = StrUtil.EMPTY;

    private String addTime = StrUtil.EMPTY;

    private String updateUser = StrUtil.EMPTY;

    private String updateTime = StrUtil.EMPTY;

    private String applyUser = StrUtil.EMPTY;

    private String applyTime = StrUtil.EMPTY;

    private String verifyUser = StrUtil.EMPTY;

    private String verifyTime = StrUtil.EMPTY;

    public void clearUpdateInfo() {
        this.applyTime = StrUtil.EMPTY;
        this.applyUser = StrUtil.EMPTY;
        this.verifyUser = StrUtil.EMPTY;
        this.verifyTime = StrUtil.EMPTY;
    }
}
