package com.ht.cloud.bo.instruction;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description: 公共指令类
 * @author: JiachengLai
 * @create: 2021-05-09
 **/
public abstract class BaseInstruction {

    /**
     * 生成直接指令
     *
     * @param directIns 直接指令码
     */
    public abstract String generateDirectInstructionFrame(String directIns);

    /**
     * 生成间接指令（遥控注入数据）
     *
     * @param indirectIns 间接指令码
     */
    public abstract String generateIndirectInstructionBlock(String indirectIns);

    /**
     * 生成间接指令（注入数据遥控帧格式）
     *
     * @param indirectIns 间接指令码
     */
    public abstract String generateIndirectInstructionFrame(String indirectIns);

    /**
     * 指令块转指令帧（用于前端页面自定义数据块或数据库中数据块发送）
     *
     * @param data 指令块
     */
    public abstract String generateInstructionFrame(String data);

    /**
     * 根据指令模板和指令配置生成程控指令块
     *
     * @param templateId b_instruction_template表id
     * @param configMap  模板指令配置项，key-r_template_instruction表id value-用户指令选项
     * @param startTime  任务开始时间
     * @param endTime    任务结束时间
     */
    public abstract String generateInstructionBlock(Long templateId, Map<Long, String> configMap, LocalDateTime startTime, LocalDateTime endTime);

}
