package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.enums.*;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-26
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RTelemetryPlanInstruction implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 指令类型 1-直接指令 2-间接指令 3-程控指令块 4-程控数据块 ,参考：InstructionTypeEnum
     */
    private InstructionTypeEnum instructionType;

    /**
     * 指令内容
     */
    private String content;

    /**
     * 指令包装后内容
     */
    private String contentBlock;

    /**
     * 指令发送到地面站内容
     */
    private String contentSend;

    /**
     * 若为直接/间接指令，则填对应b_instruction表中id
     */
    private Long instructionId;

    /**
     * 指令执行顺序
     */
    private Integer sort;

    /**
     * 指令描述
     */
    private String description;

    /**
     * 0-等待处理
     * 12-前判中 13-前判通过
     * 21-等待发送 22-发送中 23-发送成功 24-发送失败
     * 31-等待后判 32-后判中 33-后判成功 34-后判失败
     * 41-上注成功
     */
    private InstructionStatusEnum sendStatus;

    /**
     * 发送描述
     */
    private String sendDesc;

    /**
     * 指令插入时间
     */
    private LocalDateTime insertTime;

    /**
     * 指令状态更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 上注指令的遥测圈次id
     */
    private Long telemetryPlanId;

    /**
     * 指令对应的任务类型
     */
    private Integer taskType;

    /**
     * 指令对应的任务id
     */
    private Long taskId;

    /**
     * 1-自动上注 2-手动上注
     */
    private Integer sendType;

    /**
     * 1 自动发送指令 2 听口令指令';
     */
    private InsSendTypeEnum instructionSendType;

    /**
     * 指令重新发送次数
     */
    private Integer resendCount = 0;

    /**
     * 地面站标识
     */
    private String stationMark;

    /**
     * 指令插入人员
     */
    private Long insertUserId;

    /**
     * 指令分组
     */
    private Long groupId;

    /**
     * 队列名称
     */
    private String queueName = QueueTypeEnum.TELEMETRY.getName();

    /**
     * Group信息
     */
    private String groupInfo;

    /**
     * 卫星ID，软件上注指令，必存，其他类型可为空
     */
    private Long satelliteId;

    @TableField(exist = false)
    private Boolean isPass = false;

    /**
     * 指令代号类型
     */
    @TableField(exist = false)
    private String hyCodeType;

    /**
     * 当前指令下是否有分组
     */
    @TableField(exist = false)
    private List<RTelemetryPlanInstruction> groupPlanInsList;

    /**
     * 这2个字段用于缓存前后判的类型
     */
    @TableField(exist = false)
    private String beforeWatchType;


    @TableField(exist = false)
    private String afterWatchType;

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        RTelemetryPlanInstruction other = (RTelemetryPlanInstruction) obj;
        if (id == null) {
            return other.id == null;
        } else {
            return id.equals(other.id);
        }
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + ((id == null) ? 0 : id.hashCode());
        return result;
    }

}
