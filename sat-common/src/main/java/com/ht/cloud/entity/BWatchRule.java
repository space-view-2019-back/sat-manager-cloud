package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.enums.WatchTargetEnum;
import com.ht.cloud.enums.WatchTypeEnum;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2022-08-11
 */
@Data
@NoArgsConstructor
@Builder
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class BWatchRule implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 判读类型
     11 直接指令公共前判
     12 直接指令公共后判
     21 间接指令公共前判
     22 间接指令公共后判
     31 程控数据块公共前判
     32 程控数据块公共后判
     41 程控指令块公共前判
     42 程控指令块公共后判
     51 指令私有前判
     52 指令私有后判
     61 故障指令私有前判
     62 故障指令私有后判
     71 故障指令组私有前判
     72 故障指令组私有后判
     101 遥测参数判读规则
     102 自定义参数判读规则
     201 故障判读规则
     */
    private WatchTypeEnum type;

    /**
     * 判读关联数据id，如指令id、遥测参数id、自定义参数id、故障id
     */
    private Long typeId;

    /**
     * 判读公式
     */
    private String formula;

    /**
     * 判读通过执行措施
     */
    private String successHandleConfig;

    /**
     * 判读失败执行措施
     */
    private String failHandleConfig;

    /**
     * 卫星id
     */
    private Long satelliteId;

    /**
     * 状态，true-启用 false-禁用
     */
    private boolean status;

    /**
     * 分组ID
     */
    private WatchTargetEnum target;

    /**
     * 前端用
     */
    @TableField(exist = false)
    private Long fakeId;


    /**
     * 规则订阅的时候用
     */
    @TableField(exist = false)
    private Long  subscribeId;

    /**
     * 描述
     */
    private String ruleDesc;

    /**
     * 操作人员
     */
    private Long updateUserId;

    /**
     * 参数ID，只有参数配置才有
     */
    private Long paramId;

    /**
     * 更新时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;


    /**
     * ID判读公式
     */
    @TableField(exist = false)
    private String idFormula;
}
