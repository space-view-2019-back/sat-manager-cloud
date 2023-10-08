package com.ht.cloud.model.dto.ins;

import com.ht.cloud.model.dto.InstructionApplyInfoDTO;
import com.ht.cloud.model.enums.InstructionAddStatusEnum;
import com.ht.cloud.model.enums.InstructionTypeEnum;
import com.ht.cloud.utils.JacksonUtil;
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
    private InstructionAddStatusEnum status;

    /**
     * 类型
     * */
    private InstructionTypeEnum type;

    /**
     * 卫星ID
     */
    private Long satelliteId;

    private boolean showDetail = false;

    /**
    * 登录用户
    * */
    private Long loginId;
    private String loginIdStr;


    public void setLoginId(Long loginId) {
        this.loginId = loginId;
        this.loginIdStr = JacksonUtil.toJsonString(new InstructionApplyInfoDTO(loginId)) ;
    }
}
