package com.ht.cloud.controller;


import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.instruction.InstructionFactory;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/instructionTemplate")
public class InstructionTemplateController {
    @Autowired
    public IBInstructionTemplateService instructionTemplateService;

    @Autowired
    public IRTemplateBlockCategoryService templateBlockCategoryService;

    @Autowired
    public IBInstructionBlockCategoryDetailService instructionBlockCategoryDetailService;

    @Autowired
    public IBBlockCategoryService blockCategoryService;

    @Autowired
    public IRDataBlockInstructionCategoryTypeService dataBlockInstructionCategoryTypeService;

    @Autowired
    public IBDataBlockTypeService dataBlockTypeService;

    @Autowired
    public IBDataBlockTypeDetailService dataBlockTypeDetailService;

    /**
     * 根据卫星ID获取指令模板及模板详情
     *
     * @param satelliteId 卫星id
     */
    @RequestMapping(value = "/getInstructionTemplateDetails")
    public CommonResponse<?> getInstructionTemplateDetails(Long satelliteId) {
        /* 获取卫星的所有指令模板 */
        List<BInstructionTemplate> instructionTemplates = instructionTemplateService.lambdaQuery().eq(BInstructionTemplate::getSatelliteId, satelliteId).list();
        /* 获取指令模板的具体详情 */
        instructionTemplates.forEach(instructionTemplate -> {
            /* 获取指令模板块类详情 */
            List<Long> blockCategoryIdList = ServiceUtil.util.templateBlockCategoryService.lambdaQuery().eq(RTemplateBlockCategory::getInstructionTemplateId, instructionTemplate.getId())
                    .orderByAsc(RTemplateBlockCategory::getBlockCategorySort).list()
                    .stream().map(RTemplateBlockCategory::getBlockCategoryId).collect(Collectors.toList());
            // 确保数组顺序与blockCategorySort一致
            List<BBlockCategory> blockCategoryList = new ArrayList<>();
            Map<Long, BBlockCategory> idBlockCategoryMap = ServiceUtil.util.blockCategoryService.lambdaQuery().in(BBlockCategory::getId, blockCategoryIdList).list()
                    .stream().collect(Collectors.toMap(BBlockCategory::getId, e -> e));
            blockCategoryIdList.forEach(blockCategoryId -> {
                blockCategoryList.add(idBlockCategoryMap.get(blockCategoryId));
            });
            instructionTemplate.setBlockCategoryList(blockCategoryList);

            /* 获取块类型中的指令详情 或 数据块类型详情 */
            blockCategoryList.forEach(blockCategory -> {
                Long categoryId = blockCategory.getId();
                switch (blockCategory.getType()) {
                    case 1:
                        List<BInstructionBlockCategoryDetail> instructionBlockCategoryDetails = instructionBlockCategoryDetailService.lambdaQuery().eq(BInstructionBlockCategoryDetail::getCategoryId, categoryId)
                                .orderByAsc(BInstructionBlockCategoryDetail::getOffsetTimeType, BInstructionBlockCategoryDetail::getOffsetTime)
                                .list();
                        blockCategory.setInstructionBlockCategoryDetailList(instructionBlockCategoryDetails);
                        instructionBlockCategoryDetails.forEach(instructionBlockCategoryDetail -> {
                            if (instructionBlockCategoryDetail.getInstructionType() == 1) {
                                String insId = instructionBlockCategoryDetail.getInstructionOption();
                                BInstruction instruction = JacksonUtil.parseObject(
                                        ServiceUtil.util.redisService.hGet(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTIONID_BINSTRUCTION, insId).toString()
                                        , BInstruction.class);
                                instructionBlockCategoryDetail.setInstruction(instruction);
                            }
                        });
                        break;
                    case 2:
                        List<RDataBlockInstructionCategoryType> dataBlockInstructionCategoryTypes = ServiceUtil.util.dataBlockInstructionCategoryTypeService.lambdaQuery()
                                .eq(RDataBlockInstructionCategoryType::getCategoryId, categoryId)
                                .orderByAsc(RDataBlockInstructionCategoryType::getSort).list();
                        blockCategory.setDataBlockInstructionCategoryTypeList(dataBlockInstructionCategoryTypes);
                        /* 再获取数据块条数据类型 */
                        dataBlockInstructionCategoryTypes.forEach(dataBlockInstructionCategoryType -> {
                            BDataBlockType dataBlockType = ServiceUtil.util.dataBlockTypeService.lambdaQuery()
                                    .eq(BDataBlockType::getId, dataBlockInstructionCategoryType.getTypeId()).one();
                            dataBlockInstructionCategoryType.setDataBlockType(dataBlockType);
                            /* 在获取数据块条数据类型详情数据 */
                            List<BDataBlockTypeDetail> dataBlockTypeDetails = dataBlockTypeDetailService.lambdaQuery()
                                    .eq(BDataBlockTypeDetail::getDataBlockTypeId, dataBlockType.getId())
                                    .orderByAsc(BDataBlockTypeDetail::getByteOffset)
                                    .list();
                            dataBlockType.setDataBlockTypeDetailList(dataBlockTypeDetails);
                        });
                        break;
                    default:
                }
            });
        });
        return CommonResponse.success(instructionTemplates);
    }

    /**
     * 根据指令模板生成模板指令
     *
     * @param satelliteId             卫星id
     * @param templateId              指令模板id
     * @param startTime               任务开始时间
     * @param endTime                 任务结束时间
     * @param idSelectedOptionMapJson key-b_instruction_block_category_detail或b_data_block_type_detail表id value-用户的选项或输入值
     */
    @RequestMapping(value = "/generateTemplateInstruction")
    public CommonResponse<?> generateTemplateInstruction(Long satelliteId, Long templateId
            , String startTime, String endTime, @RequestParam("idSelectedOptionMap") String idSelectedOptionMapJson) {
        try {
            Map<Long, String> idSelectedOptionMap = new HashMap<>();
            JacksonUtil.parseObject(idSelectedOptionMapJson, HashMap.class).forEach((key, value) -> {
                idSelectedOptionMap.put(Long.parseLong(key.toString()), value.toString());
            });
            List<String> instructions = new InstructionFactory(satelliteId).generateTemplateInstruction(templateId,
                    startTime, endTime, idSelectedOptionMap);
            return CommonResponse.success(instructions);
        } catch (Exception e) {
            log.error("模板指令生成错误！", e);
            return CommonResponse.error(e.getMessage());
        }
    }
}
