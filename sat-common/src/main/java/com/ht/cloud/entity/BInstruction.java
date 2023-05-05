package com.ht.cloud.entity;

import cn.hutool.core.collection.CollectionUtil;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.ht.cloud.dto.InstructionApplyInfoDTO;
import com.ht.cloud.enums.InstructionAddStatusEnum;
import com.ht.cloud.enums.InstructionTypeEnum;
import com.ht.cloud.enums.OperateTypeEnum;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class BInstruction implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * id 雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 参数code
     */
    private String code;

    /**
     * 文件代号
     */
    private String fileCode;

    /**
     * 参数name
     */
    private String name;

    /**
     * 指令类型 1-直接指令 2-间接指令 3-程控指令块 4-程控数据块 ,参考：InstructionTypeEnum
     */
    private InstructionTypeEnum type;

    /**
     * 指令内容
     */
    private String content;

    /**
     * 指令包装内容
     */
    @TableField(exist = false)
    private String contentBlock;

    /**
     * 是否可以发送该指令  t-不可以  f - 可以
     */
    private Boolean isDisable = false;

    /**
     * satellite表id
     */
    private Long satelliteId;

    /**
     * 指令类型
     */
    private String category;


    /**
     * 分组ID
     */
    private Long groupId;

    /**
     * 校对人
     */
    private Long verifyId;

    /**
     * 审核人
     */
    private String applyInfo;

    /**
     * 指令当前状态
     */
    private InstructionAddStatusEnum status;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;

    /**
     * 操作类型（会记录最后一个类型）
     */
    private OperateTypeEnum operateType;

    @TableField(exist = false)
    private String groupInfo;

    @TableField(exist = false)
    private SInstructionUpdateLog updateLog;

    @TableField(exist = false)
    private String satelliteName;

    @TableField(exist = false)
    private String statusDesc;

    @TableField(exist = false)
    private String typeDesc;

    @TableField(exist = false)
    private List<InstructionApplyInfoDTO> applyInfoList;

    public void setApplyInfo(String applyInfo) {
        this.applyInfo = applyInfo;
        if(StrUtil.isNotEmpty(applyInfo)){
            this.applyInfoList = JacksonUtil.jsonToList(applyInfo,InstructionApplyInfoDTO.class);
        }else{
            applyInfoList = new ArrayList<>();
        }
    }

    public void changeApplyStatus(Long userId,InstructionAddStatusEnum status) {
        applyInfoList.stream().filter(item->item.getId().equals(userId)).forEach(item->item.setStatus(status));
    }

    public boolean isApplyFinish() {
        if(CollectionUtil.isEmpty(applyInfoList)){
            return false;
        }
       return applyInfoList.stream().filter(item->InstructionAddStatusEnum.APPLY_SUCCESS.equals(item.getStatus()) ).count()
                == applyInfoList.size();
    }

    public void saveApplyInfo(){
        this.applyInfo = applyInfoJson();
    }

    public String applyInfoJson(){
        return JacksonUtil.toJsonString(applyInfoList);
    }

    public void saveApplyInfoList(List<InstructionApplyInfoDTO> applyInfoList){
        this.applyInfoList = applyInfoList;
        this.applyInfo = JacksonUtil.toJsonString(applyInfoList);
    }

}
