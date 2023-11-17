package com.ht.cloud.model.dto.ins;

import com.ht.cloud.model.enums.InstructionApplyStatus;
import com.ht.cloud.model.enums.InstructionTypeEnum;
import lombok.Data;

import java.util.List;

@Data
public class QueryInsDTO {

    /**
     * 分组ID
     */
    private List<Long> groupIdList;

    /**
     * 状态
     */
    private InstructionApplyStatus status;

    /**
     * 类型
     */
    private InstructionTypeEnum type;

    /**
     * 卫星ID
     */
    private Long satelliteId;

    private List<Long> satelliteIdList;

    private boolean showDetail = false;
    private boolean count = false;

    /**
     * 登录用户
     */
    private Long loginId;
    private String loginIdStr;


    public void setLoginId(Long loginId) {
        this.loginId = loginId;
        this.loginIdStr = loginId.toString();
    }
}
