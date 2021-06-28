package com.ht.cloud.bo.instruction;

import com.ht.cloud.entity.BInstruction;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description: 指令工厂
 * @author: JiachengLai
 * @create: 2021-05-09
 **/

@Slf4j
@Data
public class InstructionFactory {
    /**
     * 卫星ID
     */
    private Long satelliteId;

    /**
     * 卫星指令生成类
     */
    private BaseInstruction baseInstruction;

    public InstructionFactory(Long satelliteId) {
        BSatellite satellite = ServiceUtil.util.satelliteService.getById(satelliteId);
        if (satellite == null) {
            throw new RuntimeException(String.format("构造指令生成类时，传入的卫星id(%s)不存在", satelliteId));
        }
        String pkg = "com.ht.cloud.bo.instruction.";
        String className = satellite.getEnName() + "Instruction";
        String classPath = pkg + className;
        try {
            baseInstruction = (BaseInstruction) Class.forName(classPath).newInstance();
        } catch (Exception e) {
            throw new RuntimeException(String.format("构造指令生成类时，构造的卫星指令生成类(%s)不存在", classPath));
        }
    }

    /**
     * 生成直接指令
     *
     * @param directIns 直接指令码
     */
    public String generateDirectInstructionFrame(String directIns) {
        return baseInstruction.generateDirectInstructionFrame(directIns);
    }

    /**
     * 生成直接指令
     *
     * @param directInsId 直接指令id
     */
    public String generateDirectInstructionFrame(Long directInsId) {
        BInstruction instruction = ServiceUtil.util.instructionService.getById(directInsId);
        if (instruction == null) {
            throw new RuntimeException("不存在此指令id");
        }
        return this.generateDirectInstructionFrame(instruction.getContent());
    }

    /**
     * 生成间接指令（遥控注入数据）
     *
     * @param indirectInsId 间接指令码指令id
     */
    public String generateIndirectInstructionBlock(Long indirectInsId) {
        BInstruction instruction = ServiceUtil.util.instructionService.getById(indirectInsId);
        if (instruction == null) {
            throw new RuntimeException("不存在此指令id");
        }
        return baseInstruction.generateIndirectInstructionBlock(instruction.getContent());
    }

    /**
     * 生成间接指令（遥控注入数据）
     *
     * @param indirectIns 间接指令码
     */
    public String generateIndirectInstructionBlock(String indirectIns) {
        return baseInstruction.generateIndirectInstructionBlock(indirectIns);
    }

    /**
     * 生成间接指令（注入数据遥控帧格式）
     *
     * @param indirectIns 间接指令码
     */
    public String generateIndirectInstructionFrame(String indirectIns) {
        return baseInstruction.generateIndirectInstructionFrame(indirectIns);
    }

    /**
     * 生成间接指令（注入数据遥控帧格式）
     *
     * @param indirectInsId 间接指令码指令id
     */
    public String generateIndirectInstructionFrame(Long indirectInsId) {
        BInstruction instruction = ServiceUtil.util.instructionService.getById(indirectInsId);
        if (instruction == null) {
            throw new RuntimeException("不存在此指令id");
        }
        return this.generateIndirectInstructionFrame(instruction.getContent());
    }

    /**
     * 指令块转指令帧（用于前端页面自定义数据块或数据库中数据块发送）
     *
     * @param data 指令块
     */
    public String generateInstructionFrame(String data) {
        return baseInstruction.generateInstructionFrame(data);
    }

    /**
     * 根据指令模板和指令配置生成程控指令块
     *
     * @param templateId b_instruction_template表id
     * @param configMap  模板指令配置项，key-r_template_instruction表id value-用户指令选项
     * @param startTime  任务开始时间
     * @param endTime    任务结束时间
     */
    public String generateInstructionBlock(Long templateId, Map<Long, String> configMap, String startTime, String endTime) {
        LocalDateTime start = DateUtil.parseLocalDateTime(startTime, "yyyy-MM-dd HH:mm:ss");
        LocalDateTime end = DateUtil.parseLocalDateTime(endTime, "yyyy-MM-dd HH:mm:ss");
        return baseInstruction.generateInstructionBlock(templateId, configMap, start, end);
    }

    /**
     * 根据指令模板和指令配置生成程控指令块
     *
     * @param templateId b_instruction_template表id
     * @param configMap  模板指令配置项，key-r_template_instruction表id value-用户指令选项
     * @param startTime  任务开始时间
     * @param endTime    任务结束时间
     */
    public String generateInstructionBlock(Long templateId, Map<Long, String> configMap, LocalDateTime startTime, LocalDateTime endTime) {
        return baseInstruction.generateInstructionBlock(templateId, configMap, startTime, endTime);
    }
}
