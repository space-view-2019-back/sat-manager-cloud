package com.ht.cloud.controller;


import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.exception.InvalidParamException;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.instruction.InstructionFactory;
import com.ht.cloud.model.dto.QueryEfTemplateDetailDto;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.vo.ef.*;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StringUtil;
import jakarta.validation.Valid;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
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

    @Autowired
    public ISUserService userService;

    @Autowired
    public IBSatelliteService satelliteService;

    /**
     * 根据卫星ID获取指令模板及模板详情
     *
     * @param satelliteId  卫星id
     * @param templateType 任务指令模板类型，详见TemplateTypeEnum
     */
    @RequestMapping("/getInstructionTemplateDetails")
    @SaCheckPermission(value = {"instructionManagement:display", "instructionGenerator:display", "taskManagement:manage"}, mode = SaMode.OR)
    public CommonResponse<?> getInstructionTemplateDetails(Long satelliteId, Integer templateType) {
        /* 获取卫星的所有指令模板 */
        List<BInstructionTemplate> instructionTemplates = this.instructionTemplateService.lambdaQuery()
                .eq(ObjectUtil.isNotEmpty(satelliteId), BInstructionTemplate::getSatelliteId, satelliteId)
                .eq(ObjectUtil.isNotEmpty(templateType), BInstructionTemplate::getType, templateType)
                .orderByAsc(BInstructionTemplate::getSort)
                .list();
        /* 获取指令模板的具体详情 */
        instructionTemplates.forEach(instructionTemplate -> {
            /* 获取指令模板块类详情 */
            List<Long> blockCategoryIdList = this.templateBlockCategoryService.lambdaQuery()
                    .eq(RTemplateBlockCategory::getInstructionTemplateId, instructionTemplate.getId())
                    .orderByAsc(RTemplateBlockCategory::getSort)
                    .list()
                    .stream()
                    .map(RTemplateBlockCategory::getBlockCategoryId)
                    .collect(Collectors.toList());
            // 确保数组顺序与blockCategorySort一致
            List<BBlockCategory> blockCategoryList = new ArrayList<>();
            Map<Long, BBlockCategory> idBlockCategoryMap =
                    this.blockCategoryService.lambdaQuery()
                            .in(BBlockCategory::getId, blockCategoryIdList)
                            .list()
                            .stream()
                            .collect(Collectors.toMap(BBlockCategory::getId, e -> e));
            blockCategoryIdList.forEach(blockCategoryId -> {
                blockCategoryList.add(idBlockCategoryMap.get(blockCategoryId));
            });
            instructionTemplate.setBlockCategoryList(blockCategoryList);

            /* 获取模板更新人，模板创建人 */
            Long createUserId = instructionTemplate.getCreateUserId();
            if (ObjectUtil.isNotNull(createUserId)) {
                List<SUser> createUsers = this.userService.lambdaQuery()
                        .select(SUser::getId, SUser::getNickname)
                        .eq(SUser::getId, createUserId)
                        .list();
                if (CollectionUtil.isNotEmpty(createUsers)) {
                    instructionTemplate.setCreateUser(createUsers.get(0));
                }
            }
            Long updateUserId = instructionTemplate.getUpdateUserId();
            if (ObjectUtil.isNotNull(updateUserId)) {
                List<SUser> updateUsers = this.userService.lambdaQuery()
                        .select(SUser::getId, SUser::getNickname)
                        .eq(SUser::getId, updateUserId)
                        .list();
                if (CollectionUtil.isNotEmpty(updateUsers)) {
                    instructionTemplate.setUpdateUser(updateUsers.get(0));
                }
            }

            /* 获取块类型中的指令详情 或 数据块类型详情 */
            blockCategoryList.forEach(blockCategory -> {
                Long categoryId = blockCategory.getId();
                switch (blockCategory.getType()) {
                    case 1:
                        List<BInstructionBlockCategoryDetail> instructionBlockCategoryDetails =
                                this.instructionBlockCategoryDetailService.lambdaQuery()
                                        .eq(BInstructionBlockCategoryDetail::getCategoryId, categoryId)
                                        .orderByAsc(BInstructionBlockCategoryDetail::getOffsetTimeType, BInstructionBlockCategoryDetail::getOffsetTime)
                                        .list();
                        blockCategory.setInstructionBlockCategoryDetailList(instructionBlockCategoryDetails);
                        break;
                    case 2:
                        List<RDataBlockInstructionCategoryType> dataBlockInstructionCategoryTypes =
                                this.dataBlockInstructionCategoryTypeService.lambdaQuery()
                                        .eq(RDataBlockInstructionCategoryType::getCategoryId, categoryId)
                                        .orderByAsc(RDataBlockInstructionCategoryType::getSort).list();
                        blockCategory.setDataBlockInstructionCategoryTypeList(dataBlockInstructionCategoryTypes);
                        /* 再获取数据块条数据类型 */
                        dataBlockInstructionCategoryTypes.forEach(dataBlockInstructionCategoryType -> {
                            BDataBlockType dataBlockType = this.dataBlockTypeService.lambdaQuery()
                                    .eq(BDataBlockType::getId, dataBlockInstructionCategoryType.getTypeId())
                                    .one();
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
     * 添加或更新指令模板
     *
     * @param instructionTemplate BInstructionTemplate对象
     */
    @RequestMapping("/saveOrUpdateInstructionTemplate")
    @SaCheckPermission(value = "instructionManagement:display")
    public CommonResponse<?> saveOrUpdateInstructionTemplate(@RequestBody BInstructionTemplate instructionTemplate) {
        Long instructionTemplateId = instructionTemplate.getId();

        /* 删除指令模板详情r_template_block_category相关数据 */
        LocalDateTime now = LocalDateTime.now();
        if (ObjectUtil.isNotNull(instructionTemplateId)) {
            this.templateBlockCategoryService.lambdaUpdate()
                    .eq(RTemplateBlockCategory::getInstructionTemplateId, instructionTemplateId)
                    .remove();
        } else {
            instructionTemplateId = IdUtil.getSnowflake(1, 1).nextId();
            instructionTemplate.setCreateTime(now);
        }
        instructionTemplate.setId(instructionTemplateId);
        instructionTemplate.setUpdateTime(now);

        /* 添加指令模板详情数据到r_template_block_category */
        List<RTemplateBlockCategory> templateBlockCategoryListToSave = new ArrayList<>();
        List<BBlockCategory> blockCategoryList = instructionTemplate.getBlockCategoryList();
        int count = 0;
        for (BBlockCategory blockCategory : blockCategoryList) {
            RTemplateBlockCategory templateBlockCategory = new RTemplateBlockCategory();
            templateBlockCategory.setInstructionTemplateId(instructionTemplateId);
            templateBlockCategory.setBlockCategoryId(blockCategory.getId());
            templateBlockCategory.setSort(++count);
            templateBlockCategoryListToSave.add(templateBlockCategory);
        }
        this.templateBlockCategoryService.saveBatch(templateBlockCategoryListToSave);

        /* 添加指令模板到 */
        this.instructionTemplateService.saveOrUpdate(instructionTemplate);
        return CommonResponse.success();
    }

    /**
     * 根据卫星ID获取数据块模板及详情
     *
     * @param satelliteId 卫星id
     */
    @RequestMapping("/getDataBlockTemplateDetails")
    @SaCheckPermission(value = "instructionManagement:display")
    public CommonResponse<?> getDataBlockTemplateDetails(Long satelliteId) {
        List<BBlockCategory> blockCategories = this.blockCategoryService.lambdaQuery()
                .eq(ObjectUtil.isNotEmpty(satelliteId), BBlockCategory::getSatelliteId, satelliteId)
                .eq(BBlockCategory::getType, 2)
                .orderByAsc(BBlockCategory::getSort)
                .list();

        blockCategories.forEach(blockCategory -> {
            Long categoryId = blockCategory.getId();
            List<RDataBlockInstructionCategoryType> dataBlockInstructionCategoryTypes = this.dataBlockInstructionCategoryTypeService.lambdaQuery()
                    .eq(RDataBlockInstructionCategoryType::getCategoryId, categoryId)
                    .orderByAsc(RDataBlockInstructionCategoryType::getSort).list();
            blockCategory.setDataBlockInstructionCategoryTypeList(dataBlockInstructionCategoryTypes);
            /* 再获取数据块条数据类型 */
            dataBlockInstructionCategoryTypes.forEach(dataBlockInstructionCategoryType -> {
                BDataBlockType dataBlockType = this.dataBlockTypeService.lambdaQuery()
                        .eq(BDataBlockType::getId, dataBlockInstructionCategoryType.getTypeId()).one();
                dataBlockInstructionCategoryType.setDataBlockType(dataBlockType);
                /* 在获取数据块条数据类型详情数据 */
                List<BDataBlockTypeDetail> dataBlockTypeDetails = dataBlockTypeDetailService.lambdaQuery()
                        .eq(BDataBlockTypeDetail::getDataBlockTypeId, dataBlockType.getId())
                        .orderByAsc(BDataBlockTypeDetail::getByteOffset)
                        .list();
                dataBlockType.setDataBlockTypeDetailList(dataBlockTypeDetails);
            });
        });
        return CommonResponse.success(blockCategories);
    }

    /**
     * 添加或更新数据块模板
     *
     * @param blockCategory BBlockCategory对象
     */
    @RequestMapping("/saveOrUpdateDataBlockTemplate")
    @SaCheckPermission(value = "instructionManagement:display")
    public CommonResponse<?> saveOrUpdateDataBlockContentTemplate(@RequestBody BBlockCategory blockCategory) {
        Long blockCategoryId = blockCategory.getId();

        /* 若为更新数据块模板，先删除数据块模板在r_data_block_instruction_category_type的数据 */
        if (ObjectUtil.isNotNull(blockCategoryId)) {
            this.dataBlockInstructionCategoryTypeService.lambdaUpdate()
                    .eq(RDataBlockInstructionCategoryType::getCategoryId, blockCategoryId)
                    .remove();
        } else {
            blockCategoryId = IdUtil.getSnowflake(1, 1).nextId();
        }
        blockCategory.setId(blockCategoryId);

        /* 添加数据块模板详情 */
        List<RDataBlockInstructionCategoryType> categoryTypes = blockCategory.getDataBlockInstructionCategoryTypeList();
        Long finalBlockCategoryId = blockCategoryId;
        categoryTypes.forEach(categoryType -> categoryType.setCategoryId(finalBlockCategoryId));
        this.dataBlockInstructionCategoryTypeService.saveBatch(categoryTypes);

        /* 添加或更新数据块模板 */
        this.blockCategoryService.saveOrUpdate(blockCategory);

        return CommonResponse.success();
    }

    @RequestMapping("/changeOpenApiStatus")
    @SaCheckPermission(value = "instructionManagement:display")
    public CommonResponse<?> changeOpenApiStatus(@RequestBody BInstructionTemplate template) {
        if (ObjectUtil.isNull(template.getId())
                || ObjectUtil.isNull(instructionTemplateService.getById(template.getId()))) {
            return CommonResponse.error("ID错误");
        }
        instructionTemplateService.lambdaUpdate().eq(BInstructionTemplate::getId, template.getId()).set(BInstructionTemplate::isOpenApi, template.isOpenApi()).update();
        return CommonResponse.success();
    }

    /**
     * 根据卫星ID获取数据块数据域模板及详情
     *
     * @param satelliteId 卫星id
     */
    @RequestMapping("/getDataBlockContentTemplateDetails")
    @SaCheckPermission(value = "instructionManagement:display")
    public CommonResponse<?> getDataBlockContentTemplateDetails(Long satelliteId) {
        List<BDataBlockType> dataBlockTypes = this.dataBlockTypeService.lambdaQuery()
                .eq(ObjectUtil.isNotNull(satelliteId), BDataBlockType::getSatelliteId, satelliteId)
                .list();

        /* 在获取数据块条数据类型详情数据 */
        dataBlockTypes.forEach(dataBlockType -> {
            List<BDataBlockTypeDetail> dataBlockTypeDetails = dataBlockTypeDetailService.lambdaQuery()
                    .eq(BDataBlockTypeDetail::getDataBlockTypeId, dataBlockType.getId())
                    .orderByAsc(BDataBlockTypeDetail::getByteOffset)
                    .list();
            dataBlockType.setDataBlockTypeDetailList(dataBlockTypeDetails);
        });

        return CommonResponse.success(dataBlockTypes);
    }

    /**
     * 添加或更新数据块数据域模板
     *
     * @param dataBlockType BDataBlockType对象
     */
    @RequestMapping("/saveOrUpdateDataBlockContentTemplate")
    @SaCheckPermission(value = "instructionManagement:display")
    public CommonResponse<?> saveOrUpdateDataBlockContentTemplate(@RequestBody BDataBlockType dataBlockType) {
        Long dataBlockTypeId = dataBlockType.getId();
        /* 删除数据块数据域详情 */
        if (ObjectUtil.isNotNull(dataBlockTypeId)) {
            this.dataBlockTypeDetailService.lambdaUpdate()
                    .eq(BDataBlockTypeDetail::getDataBlockTypeId, dataBlockTypeId)
                    .remove();
        } else {
            dataBlockTypeId = IdUtil.getSnowflake(1, 1).nextId();
        }
        dataBlockType.setId(dataBlockTypeId);

        /* 新建数据块数据域详情 */
        List<BDataBlockTypeDetail> dataBlockTypeDetails = dataBlockType.getDataBlockTypeDetailList();
        Long finalDataBlockTypeId = dataBlockTypeId;
        dataBlockTypeDetails.forEach(dataBlockTypeDetail -> dataBlockTypeDetail.setDataBlockTypeId(finalDataBlockTypeId));
        this.dataBlockTypeDetailService.saveBatch(dataBlockTypeDetails);

        /* 新建或更新数据块数据域模板 */
        this.dataBlockTypeService.saveOrUpdate(dataBlockType);

        return CommonResponse.success();
    }

    /**
     * 根据卫星ID获取指令块模板及详情
     *
     * @param satelliteId 卫星id
     */
    @RequestMapping("/getInstructionBlockTemplateDetails")
    @SaCheckPermission(value = "instructionManagement:display")
    public CommonResponse<?> getInstructionBlockTemplateDetails(Long satelliteId) {
        List<BBlockCategory> blockCategories = this.blockCategoryService.lambdaQuery()
                .eq(ObjectUtil.isNotEmpty(satelliteId), BBlockCategory::getSatelliteId, satelliteId)
                .eq(BBlockCategory::getType, 1)
                .orderByAsc(BBlockCategory::getSort)
                .list();

        /* 获取块类型中的指令详情 或 数据块类型详情 */
        blockCategories.forEach(blockCategory -> {
            Long categoryId = blockCategory.getId();
            List<BInstructionBlockCategoryDetail> instructionBlockCategoryDetails =
                    instructionBlockCategoryDetailService.lambdaQuery()
                            .eq(BInstructionBlockCategoryDetail::getCategoryId, categoryId)
                            .orderByAsc(BInstructionBlockCategoryDetail::getOffsetTimeType, BInstructionBlockCategoryDetail::getOffsetTime)
                            .list();
            blockCategory.setInstructionBlockCategoryDetailList(instructionBlockCategoryDetails);
        });
        return CommonResponse.success(blockCategories);
    }

    /**
     * 添加或更新指令块模板
     *
     * @param blockCategory BBlockCategory对象
     */
    @RequestMapping("/saveOrUpdateInstructionBlockTemplate")
    @SaCheckPermission(value = "instructionManagement:display")
    public CommonResponse<?> saveOrUpdateInstructionBlockTemplate(@RequestBody BBlockCategory blockCategory) {
        Long blockCategoryId = blockCategory.getId();

        /* 若为更新指令块模板，先删除指令块模板在b_instruction_block_category_detail的数据 */
        if (ObjectUtil.isNotNull(blockCategoryId)) {
            this.instructionBlockCategoryDetailService.lambdaUpdate()
                    .eq(BInstructionBlockCategoryDetail::getCategoryId, blockCategoryId)
                    .remove();
        } else {
            blockCategoryId = IdUtil.getSnowflake(1, 1).nextId();
        }

        /* 添加指令块模板详情 */
        blockCategory.setId(blockCategoryId);
        List<BInstructionBlockCategoryDetail> instructionBlockCategoryDetails = blockCategory.getInstructionBlockCategoryDetailList();
        Long finalBlockCategoryId = blockCategoryId;
        instructionBlockCategoryDetails.forEach(instructionBlockCategoryDetail -> instructionBlockCategoryDetail.setCategoryId(finalBlockCategoryId));
        this.instructionBlockCategoryDetailService.saveBatch(instructionBlockCategoryDetails);

        /* 添加或更新指令块模板 */
        this.blockCategoryService.saveOrUpdate(blockCategory);

        return CommonResponse.success();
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
    @RequestMapping("/generateTemplateInstruction")
    @SaCheckPermission(value = "instructionGenerator:display")
    public CommonResponse<?> generateTemplateInstruction(Long satelliteId, Long templateId
            , String startTime, String endTime, @RequestParam("idSelectedOptionMap") String idSelectedOptionMapJson) {
        try {
            Map<Long, String> idSelectedOptionMap = new HashMap<>();
            if (StringUtil.isNotEmpty(idSelectedOptionMapJson)) {
                JacksonUtil.parseObject(idSelectedOptionMapJson, HashMap.class).forEach((key, value) -> {
                    idSelectedOptionMap.put(Long.parseLong(key.toString()), value.toString());
                });
            }
            List<String> instructions = new InstructionFactory(satelliteId)
                    .generateTemplateInstruction(templateId, startTime, endTime, idSelectedOptionMap);
            return CommonResponse.success(instructions);
        } catch (Exception e) {
            log.error("模板指令生成错误！", e);
            return CommonResponse.error(e.getMessage());
        }
    }

    /**
     * 根据指令模板生成模板指令
     *
     * @param templateParam 指令模板生成所用入参对象
     */
    @RequestMapping("/generateCustomTemplateInstruction")
    @SaCheckPermission(value = "instructionManagement:display")
    public CommonResponse<?> generateCustomTemplateInstruction(@RequestBody InstructionTemplateParam templateParam) {
        try {
            Long satelliteId = templateParam.getSatelliteId();
            BInstructionTemplate instructionTemplate = templateParam.getInstructionTemplate();
            List<BBlockCategory> blockCategories = instructionTemplate.getBlockCategoryList();
            String startTime = templateParam.getStartTime();
            String endTime = templateParam.getEndTime();
            Map<Long, String> idSelectedOptionMap = templateParam.getIdSelectedOptionMap();
            blockCategories.forEach(item -> item.setApplicationId(templateParam.getApplicationId()));
            List<String> instructions = new InstructionFactory(satelliteId)
                    .generateTemplateInstruction(blockCategories, startTime, endTime, idSelectedOptionMap);
            return CommonResponse.success(instructions);
        } catch (Exception e) {
            log.error("模板指令生成错误！", e);
            return CommonResponse.error(e.getMessage());
        }
    }

    /**
     * 删除指令模板
     *
     * @param type 模板类型 1-指令模板 2-指令块模板 3-数据块模板 4-数据块数据域模板
     * @param id   被删除数据的id
     */
    @RequestMapping("/remove")
    @SaCheckPermission(value = "instructionManagement:display")
    public CommonResponse<?> remove(Integer type, Long id) {
        if (ObjectUtil.isNull(id)) {
            return CommonResponse.error("传入id为空!");
        }

        switch (type) {
            case 1: {
                /* 删除 指令模板 */
                // 删除r_template_block_category关联数据
                this.templateBlockCategoryService.lambdaUpdate()
                        .eq(RTemplateBlockCategory::getInstructionTemplateId, id)
                        .remove();
                // 删除b_instruction_template表模板数据
                this.instructionTemplateService.removeById(id);
                return CommonResponse.success();
            }
            case 2: {
                /* 删除 指令块模板 */
                // 校验此指令块模板是否正被使用
                List<RTemplateBlockCategory> templateBlockCategories =
                        this.templateBlockCategoryService.lambdaQuery()
                                .eq(RTemplateBlockCategory::getBlockCategoryId, id)
                                .list();
                if (CollectionUtil.isNotEmpty(templateBlockCategories)) {
                    // 指令块模板正在被使用，返回并报警提示
                    BInstructionTemplate template = this.instructionTemplateService.getById(templateBlockCategories.get(0).getInstructionTemplateId());
                    return CommonResponse.error(String.format("当前删除的指令块正在被指令模板%s使用，无法删除！", template.getName()));
                }
                // 删除b_instruction_block_category_detail关联数据
                this.instructionBlockCategoryDetailService.lambdaUpdate()
                        .eq(BInstructionBlockCategoryDetail::getCategoryId, id)
                        .remove();
                // 删除b_block_category表数据
                this.blockCategoryService.removeById(id);
                return CommonResponse.success();
            }
            case 3: {
                /* 删除 数据块模板 */
                // 校验此数据块模板是否正被使用
                List<RTemplateBlockCategory> templateBlockCategories =
                        this.templateBlockCategoryService.lambdaQuery()
                                .eq(RTemplateBlockCategory::getBlockCategoryId, id)
                                .list();
                if (CollectionUtil.isNotEmpty(templateBlockCategories)) {
                    // 数据块模板正在被使用，返回并报警提示
                    BInstructionTemplate template = this.instructionTemplateService.getById(templateBlockCategories.get(0).getInstructionTemplateId());
                    return CommonResponse.error(String.format("当前删除的数据块正在被指令模板%s使用，无法删除！", template.getName()));
                }
                // 删除b_instruction_block_category_detail关联数据
                this.dataBlockInstructionCategoryTypeService.lambdaUpdate()
                        .eq(RDataBlockInstructionCategoryType::getCategoryId, id)
                        .remove();
                // 删除b_block_category表数据
                this.blockCategoryService.removeById(id);
                return CommonResponse.success();
            }
            case 4: {
                /* 删除 数据块数据域模板 */
                // 校验此数据域模板是否正则被使用
                List<RDataBlockInstructionCategoryType> dataBlockContentTemplates =
                        this.dataBlockInstructionCategoryTypeService.lambdaQuery()
                                .eq(RDataBlockInstructionCategoryType::getTypeId, id)
                                .list();
                if (CollectionUtil.isNotEmpty(dataBlockContentTemplates)) {
                    // 数据块数据域模板正在被使用，返回并报警提示
                    BBlockCategory blockCategory = this.blockCategoryService.getById(dataBlockContentTemplates.get(0).getCategoryId());
                    return CommonResponse.error(String.format("当前删除的数据块数据域模板正在被数据块模板%s使用，无法删除！", blockCategory.getName()));
                }
                // 删除b_data_block_type_detail表关联数据
                this.dataBlockTypeDetailService.lambdaUpdate()
                        .eq(BDataBlockTypeDetail::getDataBlockTypeId, id)
                        .remove();
                // 删除b_data_block_type表数据
                this.dataBlockTypeService.removeById(id);
                return CommonResponse.success();
            }
            default:
                return CommonResponse.error("传入type错误!");
        }
    }

    @RequestMapping("/getAssignList")
    public CommonResponse<List<EfInsTempVo>> getAssignList(@RequestBody @Valid QueryEfTemplateDetailDto templateDetailDto) {
        //统一转大写
        Long satelliteId = null;
        if (StringUtil.isNotEmpty(templateDetailDto.getSatelliteIdentify())) {
            templateDetailDto.setSatelliteIdentify(templateDetailDto.getSatelliteIdentify().toUpperCase());
            satelliteId = satelliteService.getAssignSatellite(templateDetailDto.getSatelliteIdentify());
            if (ObjectUtil.isNull(satelliteId)) {
                return CommonResponse.errorMsg("未分配权限：" + templateDetailDto.getSatelliteIdentify());
            }
        }
        /* 获取卫星的所有指令模板 */
        List<BInstructionTemplate> instructionTemplates = this.instructionTemplateService.lambdaQuery()
                .eq(ObjectUtil.isNotNull(satelliteId), BInstructionTemplate::getSatelliteId, satelliteId)
                .in(CollectionUtil.isNotEmpty(templateDetailDto.getTemplateIdList()), BInstructionTemplate::getId, templateDetailDto.getTemplateIdList())
                .eq(BInstructionTemplate::isOpenApi, Boolean.TRUE)
                .eq(ObjectUtil.isNotNull(templateDetailDto.getType()), BInstructionTemplate::getType, templateDetailDto.getType())
                .orderByAsc(BInstructionTemplate::getSort)
                .list();
        List<EfInsTempVo> insTempVoList = new ArrayList<>();
        if (CollectionUtil.isNotEmpty(templateDetailDto.getTemplateIdList())) {
            instructionTemplates.forEach(item -> {
                templateDetailDto.getTemplateIdList().remove(item.getId());
            });
            if (CollectionUtil.isNotEmpty(templateDetailDto.getTemplateIdList())) {
                throw new InvalidParamException("未授权的模板ID：" + JacksonUtil.toJsonString(templateDetailDto.getTemplateIdList()));
            }
        }
        /* 获取指令模板的具体详情 */
        instructionTemplates.forEach(instructionTemplate -> {

            EfInsTempVo efInsTempVo = EfInsTempVo.makeVo(instructionTemplate);
            insTempVoList.add(efInsTempVo);

            /* 获取指令模板块类详情 */
            List<Long> blockCategoryIdList = this.templateBlockCategoryService.lambdaQuery()
                    .eq(RTemplateBlockCategory::getInstructionTemplateId, instructionTemplate.getId())
                    .orderByAsc(RTemplateBlockCategory::getSort)
                    .list()
                    .stream()
                    .map(RTemplateBlockCategory::getBlockCategoryId)
                    .collect(Collectors.toList());
            // 确保数组顺序与blockCategorySort一致
            List<BBlockCategory> blockCategoryList = new ArrayList<>();
            Map<Long, BBlockCategory> idBlockCategoryMap =
                    this.blockCategoryService.lambdaQuery()
                            .in(BBlockCategory::getId, blockCategoryIdList)
                            .list()
                            .stream()
                            .collect(Collectors.toMap(BBlockCategory::getId, e -> e));
            blockCategoryIdList.forEach(blockCategoryId -> {
                blockCategoryList.add(idBlockCategoryMap.get(blockCategoryId));
            });

            /* 获取块类型中的指令详情 或 数据块类型详情 */
            blockCategoryList.forEach(blockCategory -> {
                EfBlockCategoryVo efBlockCategoryVo = EfBlockCategoryVo.makeVo(blockCategory);
                efInsTempVo.getTemplateDetailList().add(efBlockCategoryVo);
                Long categoryId = blockCategory.getId();
                switch (blockCategory.getType()) {
                    case 1:
                        List<BInstructionBlockCategoryDetail> instructionBlockCategoryDetails =
                                this.instructionBlockCategoryDetailService.lambdaQuery()
                                        .eq(BInstructionBlockCategoryDetail::getCategoryId, categoryId)
                                        .eq(BInstructionBlockCategoryDetail::isOpenApi, Boolean.TRUE)
                                        .orderByAsc(BInstructionBlockCategoryDetail::getOffsetTimeType, BInstructionBlockCategoryDetail::getOffsetTime)
                                        .list();
                        instructionBlockCategoryDetails.forEach(item -> {
                            efBlockCategoryVo.getInstructionBlockList().add(EfInstructionBlockVo.makeVo(item));
                        });
                        break;
                    case 2:
                        List<RDataBlockInstructionCategoryType> dataBlockInstructionCategoryTypes =
                                this.dataBlockInstructionCategoryTypeService.lambdaQuery()
                                        .eq(RDataBlockInstructionCategoryType::getCategoryId, categoryId)
                                        .orderByAsc(RDataBlockInstructionCategoryType::getSort).list();

                        /* 再获取数据块条数据类型 */
                        dataBlockInstructionCategoryTypes.forEach(dataBlockInstructionCategoryType -> {
                            EfDataBlockDetailVo efDataBlockDetailVo = EfDataBlockDetailVo.makeVo(dataBlockInstructionCategoryType);
                            efBlockCategoryVo.getDataBlockList().add(efDataBlockDetailVo);

                            BDataBlockType dataBlockType = this.dataBlockTypeService.lambdaQuery()
                                    .eq(BDataBlockType::getId, dataBlockInstructionCategoryType.getTypeId())
                                    .one();
                            EfDataBlockTypeVo efDataBlockTypeVo = EfDataBlockTypeVo.makeVo(dataBlockType);
                            efDataBlockDetailVo.setDataBlockType(efDataBlockTypeVo);

                            /* 在获取数据块条数据类型详情数据 */
                            List<BDataBlockTypeDetail> dataBlockTypeDetails = dataBlockTypeDetailService.lambdaQuery()
                                    .eq(BDataBlockTypeDetail::getDataBlockTypeId, dataBlockType.getId())
                                    .eq(BDataBlockTypeDetail::isOpenApi, Boolean.TRUE)
                                    .orderByAsc(BDataBlockTypeDetail::getByteOffset)
                                    .list();
                            dataBlockTypeDetails.forEach(item -> {
                                efDataBlockTypeVo.getDataBlockTypeDetailList().add(EfDataBlockTypeDetailVo.makeVo(item));
                            });
                        });
                        break;
                    default:
                }
            });
        });
        return CommonResponse.success(insTempVoList);
    }

    /**
     * 指令模板生成所用入参对象
     */
    @Data
    public static class InstructionTemplateParam {
        /**
         * 卫星ID
         */
        private Long satelliteId;

        /**
         * 指令模板id（与指令模板内容二选一）
         */
        private Long templateId;

        /**
         * 指令模板对象（与指令模板id二选一）
         */
        private BInstructionTemplate instructionTemplate;

        /**
         * 开始时间
         */
        private String startTime;

        /**
         * 结束时间
         */
        private String endTime;

        /**
         * 用户输入/选择项
         */
        private Map<Long, String> idSelectedOptionMap;

        /**
         * 申请ID
         */
        private Long applicationId;
    }
}
