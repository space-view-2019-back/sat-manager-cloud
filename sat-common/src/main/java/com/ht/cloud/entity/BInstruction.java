package com.ht.cloud.entity;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ht.cloud.dto.InstructionUpdateInfoDTO;
import com.ht.cloud.enums.InstructionAddStatusEnum;
import com.ht.cloud.enums.InstructionTypeEnum;
import com.ht.cloud.enums.OperateTypeEnum;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.*;

import java.io.Serializable;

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
     * 物理删除
     */
    private boolean delete = false;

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
     * 指令当前状态
     */
    private InstructionAddStatusEnum status;

    /**
     * 操作类型（会记录最后一个类型）
     */
    private OperateTypeEnum operateType;

    /**
     * 更新信息
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String updateInfo;

    @TableField(exist = false)
    private String groupInfo;

    @TableField(exist = false)
    private InstructionUpdateInfoDTO updateInfoDTO;

    @TableField(exist = false)
    private String satelliteName;

    @TableField(exist = false)
    private String statusDesc;

    @TableField(exist = false)
    private String typeDesc;

    public void setUpdateInfo(String updateInfo) {
        this.updateInfo = updateInfo;
        if(StrUtil.isEmpty(updateInfo)){
            this.updateInfoDTO = new InstructionUpdateInfoDTO();
        }else{
            this.updateInfoDTO = JacksonUtil.parseObject(updateInfo,InstructionUpdateInfoDTO.class);
        }
    }

    public void clearUpdateInfo() {
        this.updateInfo = StrUtil.EMPTY;
        this.updateInfoDTO = null;
    }

    public void saveChangeInfo(){
        this.updateInfo = JacksonUtil.toJsonString(updateInfoDTO);
    }

    public BInstruction() {
        this.updateInfoDTO = new InstructionUpdateInfoDTO();
    }

}
