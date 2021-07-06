package com.ht.cloud.bo.instruction;

import cn.hutool.core.io.checksum.crc16.CRC16CCITTFalse;
import com.ht.cloud.utils.CalculateUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.StrUtil;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description: 苏丹指令
 * @author: JiachengLai
 * @create: 2021-05-09
 **/

public class XMU1Instruction extends BaseInstruction {

    private final String addressCode = "B447"; // 地址同步字
    private final String satCode = "347"; // 航天器标识字
    private final String xorKey = "146F"; // 异或字
    private final Map<Integer, String> methodCodeMap = new HashMap<Integer, String>() {{
        put(16, "5A");
        put(64, "69");
        put(128, "59");
        put(256, "A5");
    }};

    /**
     * 生成直接指令
     *
     * @param directIns 直接指令码
     */
    @Override
    public String generateDirectInstructionFrame(String directIns) {
        String bootCode = HexUtil.bin2Hex(StrUtil.repeat("10", 128 >> 1)); // 引导码
        String addressCode = this.addressCode; // 地址同步字
        String methodCode = "CC"; // 方式字
        return StrUtil.concat(true, bootCode, addressCode, methodCode, directIns);
    }

    /**
     * 生成间接指令（遥控注入数据）
     *
     * @param indirectIns 间接指令码
     */
    @Override
    public String generateIndirectInstructionBlock(String indirectIns) {
        /* 生成指令内容 */
        String indirectInsBlock = StrUtil.concat(true, "20", "06", "00", "01", indirectIns, "AA");
        /* 生成头内容 */
        String headerBin = StrUtil.concat(true, "00", "0", "0", "00",
                HexUtil.toFixedLengthBinString(Integer.parseInt(this.satCode, 16), 10)
                , "010000", this.getFrameLengthBin(indirectInsBlock), "00000000"); // 间接指令主导头
        String header = HexUtil.bin2Hex(headerBin);
        /* 生成差错控制域 */
        String errorControlCode = CalculateUtil.getXorSumForHex(header + indirectInsBlock); // 计算差错控制域
        return header + indirectInsBlock + errorControlCode;
    }

    /**
     * 生成间接指令（注入数据遥控帧格式）
     *
     * @param indirectIns 间接指令码
     */
    @Override
    public String generateIndirectInstructionFrame(String indirectIns) {
        return this.generateInstructionFrame(this.generateIndirectInstructionBlock(indirectIns));
    }

    /**
     * 根据指令模板和指令配置生成程控指令块
     *
     * @param templateId b_instruction_template表id
     * @param configMap  模板指令配置项，key-r_template_instruction表id value-用户指令选项
     * @param startTime  任务开始时间
     * @param endTime    任务结束时间
     */
    @Override
    public String generateInstructionBlock(Long templateId, Map<Long, String> configMap, LocalDateTime startTime, LocalDateTime endTime) {
        /*   *//* 转UTC时间，星上时间是UTC *//*
        if (startTime != null) {
            startTime = startTime.minusHours(8);
        }
        if (endTime != null) {
            endTime = endTime.minusHours(8);
        }

        *//* 获取模板指令并加载配置 *//*
        List<RTemplateInstruction> templateInstructionList = ServiceUtil.util.templateInstructionService.lambdaQuery()
                .eq(RTemplateInstruction::getTemplateId, templateId)
                .orderByAsc(RTemplateInstruction::getOffsetTime)
                .list();
        List<RTemplateInstruction> configuredTemplateInstructionList = new ArrayList<>(); // 最终处理的指令，给“可选指令”赋值上了instruction_id
        for (RTemplateInstruction templateInstruction : templateInstructionList) {
            Integer instructionType = templateInstruction.getInstructionType();
            if (TemplateInstructionTypeEnum.FIXED_INSTRUCTION.getType().equals(instructionType)) {
                *//* 固定指令直接加入指令列表 *//*
                configuredTemplateInstructionList.add(templateInstruction);
            } else if (TemplateInstructionTypeEnum.SELECTABLE_INSTRUCTION.getType().equals(instructionType)) {
                *//* 配置类指令根据配置加载 *//*
                // 校验前台是否传入配置项
                if (CollectionUtil.isEmpty(configMap)) {
                    throw new RuntimeException("模板中存在可选指令，但未传入用户配置项！");
                }
                // 根据配置项获取对应指令
                Map<String, Number> optionMap = JacksonUtil.parseObject(templateInstruction.getInstructionOption(), HashMap.class);
                String selectedConfigName = configMap.get(templateInstruction.getId());
                if (StrUtil.isBlank(selectedConfigName)) {
                    throw new RuntimeException("模板中存在可选指令，但存在未选择配置项的指令！");
                }
                // 将获取到的指令填充至指令模板
                long selectedInstructionId = Long.valueOf(optionMap.get(selectedConfigName).toString());
                if (0L == selectedInstructionId) {// 若指令id为-1，则直接取出此条指令
                    continue;
                }
                templateInstruction.setInstructionId(selectedInstructionId);
                configuredTemplateInstructionList.add(templateInstruction);
            } else if (TemplateInstructionTypeEnum.INPUT_INSTRUCTION.getType().equals(instructionType)) {
                *//* 用户输入类指令根据用户配置生成指令 *//*
                // 暂未适配。。。。。；
                continue;
            }
        }

        *//* 获取所有指令id *//*
        Set<Long> instructionIdList = configuredTemplateInstructionList.stream()
                .map(RTemplateInstruction::getInstructionId).collect(Collectors.toSet());

        *//* 获取key-instructionId value-BInstruction的Map *//*
        Map<Long, BInstruction> insIdBInsMap = ServiceUtil.util.instructionService.lambdaQuery().in(BInstruction::getId, instructionIdList).list()
                .stream().collect(Collectors.toMap(BInstruction::getId, e -> e));

        *//* 指令组装为程控指令块 *//*
        int instructionNum = configuredTemplateInstructionList.size();
        LocalDateTime base = DateUtil.toLocalDateTime("2012-07-01 00:00:00", "yyyy-MM-dd HH:mm:ss"); // 基准时间
        StringBuilder stringBuilder = new StringBuilder();
        String sign = "80"; // 程控指令块标识
        String effectiveData = HexUtil.toFixedLengthHexString(8 * instructionNum + 2, 2); // 有效数据长度，8*n+2(n为指令条数)
        String placeHolder = "00"; // 保留字
        String insNum = HexUtil.toFixedLengthHexString(instructionNum, 2); // 指令条数
        stringBuilder.append(sign).append(effectiveData).append(placeHolder).append(insNum);
        for (RTemplateInstruction tempIns : configuredTemplateInstructionList) {
            Integer offsetTimeType = tempIns.getOffsetTimeType();
            *//* 获取指令偏移的基准时间 *//*
            long insBaseTime = 0;
            if (offsetTimeType == 1) {
                *//* 程控指令块中指令时间基于任务开始时间偏移 *//*
                if (startTime == null) {
                    throw new RuntimeException("前端传入的startTime为空！");
                }
                insBaseTime = (long) (Duration.between(base, startTime).toMillis() / 1e3);
            } else if (offsetTimeType == 2) {
                *//* 程控指令块中指令时间基于任务结束时间偏移 *//*
                if (endTime == null) {
                    throw new RuntimeException("前端传入的endTime为空！");
                }
                insBaseTime = (long) (Duration.between(base, endTime).toMillis() / 1e3);
            }
            String insTime = HexUtil.toFixedLengthHexString(insBaseTime + tempIns.getOffsetTime(), 8);
            stringBuilder.append(insTime).append(insIdBInsMap.get(tempIns.getInstructionId()).getContent());
        }

        *//* 程控指令块补AA,长须需为249 *//*
        String insBlock = StrUtil.padAfter(stringBuilder.toString(), 249 << 1, "A");

        String header = "0" + this.satCode + "40FF00"; // 程控指令块固定为这个
        String errorControlCode = CalculateUtil.getXorSumForHex(header + insBlock); // 计算差错控制域
        return this.generateInstructionFrame(header + insBlock + errorControlCode);*/
        return null;
    }

    /**
     * 生成注入数据遥控帧
     *
     * @param data 遥测注入数据
     */
    @Override
    public String generateInstructionFrame(String data) {
        String bootCode = HexUtil.bin2Hex(StrUtil.repeat("10", 128 >> 1)); // 引导码
        String addressCode = this.addressCode; // 地址同步字
        String methodCode = this.calcMethodCode(data); // 计算方式字
        /* 内容加扰 */
        String encryptedData = CalculateUtil.doubleByteXorForHex(data, this.xorKey); // 加扰后注入数据
        /* 计算CRC */
        CRC16CCITTFalse crc16CCITTFalse = new CRC16CCITTFalse();
        crc16CCITTFalse.update(HexUtil.hexToBytes(encryptedData));
        String crc = StrUtil.padPre(crc16CCITTFalse.getHexValue().toUpperCase(), 4, '0');
        return StrUtil.concat(true, bootCode, addressCode, methodCode, encryptedData, crc);
    }

    /**
     * 计算方式字
     *
     * @param content 注入数据
     */
    private String calcMethodCode(String content) {
        int length = content.length();
        int byteLen = length >> 1;
        if (byteLen % 16 != 0) {
            throw new RuntimeException("计算方式字的指令长度不为16的倍数");
        }

        String methodCode = this.methodCodeMap.get(byteLen);
        if (StrUtil.isEmpty(methodCode)) {
            throw new RuntimeException("计算方式字的指令长度不合规");
        } else {
            return methodCode;
        }
    }

    /**
     * 获取主导头中的帧长（10bit）
     *
     * @param data 遥测注入数据中的数据域（9、57、121、249字节）
     * @return 二进制帧长
     */
    public String getFrameLengthBin(String data) {
        int dataByteLen = data.length() >> 1;
        if (!Arrays.asList(9, 57, 121, 249).contains(dataByteLen)) {
            throw new RuntimeException("遥测注入数据中的数据域长度不为9|57|121|249字节");
        }
        int injectionDataByteLen = 5 + dataByteLen + 2; // 主导头5字节，差错控制域2字节
        return StrUtil.padPre(Integer.toBinaryString(injectionDataByteLen - 1), 10, '0');
    }
}
