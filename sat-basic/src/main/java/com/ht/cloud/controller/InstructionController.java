package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.poi.excel.ExcelReader;
import cn.hutool.poi.excel.ExcelUtil;
import cn.hutool.poi.excel.ExcelWriter;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.excel.ImportExcelConfig;
import com.ht.cloud.model.dto.InstructionApplyInfoDTO;
import com.ht.cloud.model.dto.PageDTO;
import com.ht.cloud.model.dto.ins.*;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.InstructionAddStatusEnum;
import com.ht.cloud.model.enums.InstructionTypeEnum;
import com.ht.cloud.model.enums.OperateTypeEnum;
import com.ht.cloud.model.enums.ServiceLogTypeEnum;
import com.ht.cloud.model.vo.ins.InsLogJoinParamVO;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.annotations.Param;
import org.apache.poi.hssf.usermodel.DVConstraint;
import org.apache.poi.hssf.usermodel.HSSFDataValidation;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URLEncoder;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 指令管理
 */
@Slf4j
@RestController
@RequestMapping("instruction")
public class InstructionController {

    @Autowired
    private IBInstructionGroupService instructionGroupService;

    @Autowired
    private IBInstructionService instructionService;

    @Autowired
    private ISInstructionUpdateLogService instructionUpdateLogService;


    @Autowired
    private IRTelemetryPlanInstructionService telemetryPlanInstructionService;

    @Autowired
    private ISUserService userService;

    @Autowired
    private IRedisService redisService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IDEnumerateService enumerateService;

    @PostMapping("/saveOrUpdate")
    @SaCheckPermission(value = "insManagement:display")
    public CommonResponse<?> saveOrUpdate(@Valid @RequestBody SaveInsDTO dataDto) {
        SUser user = ExtendedStpUtil.getUserInfo(StpUtil.getLoginIdAsLong());
        Long curUserId = user.getId();
        LocalDateTime now = LocalDateTime.now();
        String time = LocalDateTimeUtil.formatNormal(now);
        boolean isAdd = ObjectUtil.isEmpty(dataDto.getId());
        SInstructionUpdateLog log = new SInstructionUpdateLog();
        BInstruction instruction = null;
        if (isAdd) {
            instruction = new BInstruction();
            log.setAfterInsInfo(JacksonUtil.toJsonString(dataDto));
            BeanUtil.copyProperties(dataDto, instruction);
            instruction.setOperateType(OperateTypeEnum.ADD);
        } else {
            /* 校验通过后，才能更新修改内容 */
            instruction = instructionService.getById(dataDto.getId());
            if (ObjectUtil.isNull(instruction)) {
                return CommonResponse.error("指令ID错误！！！");
            }
            if (InstructionAddStatusEnum.VERIFY.equals(instruction.getStatus())
                    || InstructionAddStatusEnum.APPLY.equals(instruction.getStatus())) {
                return CommonResponse.error("当前指令正在审核，禁止更新");
            }
            instruction.setOperateType(OperateTypeEnum.UPDATE);
            String beforeJson = JacksonUtil.toJsonString(instruction), afterJson = JacksonUtil.toJsonString(dataDto);
            String changeJson = JsonUtil.getChangeJson(beforeJson, afterJson, Arrays.asList("verifyId", "applyInfoList"));
            log.setAfterInsInfo(changeJson);
            log.setBeforeInsInfo(JacksonUtil.toJsonString(instruction));
            instruction.setVerifyId(dataDto.getVerifyId());
        }
        instruction.saveApplyInfoList(dataDto.getApplyInfoList());
        instruction.setUpdateTime(now);
        instruction.setStatus(InstructionAddStatusEnum.VERIFY);
        log.setOperateType(instruction.getOperateType());
        log.setInsId(dataDto.getId());
        log.setInsStatus(instruction.getStatus());
        log.setCreateUserId(curUserId);
        log.setCreateTime(now);
        instructionService.saveOrUpdate(instruction);
        log.setInsId(instruction.getId());
        instructionUpdateLogService.save(log);
        return CommonResponse.success();
    }

    @PostMapping("/exportExcel")
    @SaCheckPermission(value = "insManagement:display")
    public CommonResponse<?> exportExcel(MultipartFile file) {
        String[] fileNames = null;
        try {
            fileNames = file.getOriginalFilename().split("\\.")[0].split("_");
            if (fileNames.length != 2) {
                return CommonResponse.error("请勿修改模板的文件名");
            }
        } catch (Exception e) {
            log.info("文件名读取失败", e);
            return CommonResponse.error("请勿修改模板的文件名");
        }
        BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getCnName, fileNames[1]).last(SystemGlobalConstant.LAST_ONE).one();
        if (ObjectUtil.isNull(satellite)) {
            return CommonResponse.error("文件名未读取到卫星标识");
        }
        String redisKey = String.format("%s_%s_%s", "importExcel", satellite.getCnName(), StpUtil.getLoginIdAsLong());
        if (redisService.hasKey(redisKey)) {
            return CommonResponse.error("正在导入,请勿重复操作");
        }
        Map<String, Long> userNameMap = userService.lambdaQuery().select(SUser::getNickname, SUser::getId).list().stream().collect(Collectors.toMap(SUser::getNickname, SUser::getId));
        redisService.set(redisKey, Boolean.TRUE.toString());
        try {
            InputStream in = file.getInputStream();
            ExcelReader excelReader = ExcelUtil.getReader(in);
            excelReader.addHeaderAlias("分组", "group");
            excelReader.addHeaderAlias("文件代号", "fileCode");
            excelReader.addHeaderAlias("指令代号", "insCode");
            excelReader.addHeaderAlias("指令名称", "insName");
            excelReader.addHeaderAlias("指令类型", "insType");
            excelReader.addHeaderAlias("指令内容", "insContent");
            excelReader.addHeaderAlias("校对人", "verifyInfo");
            excelReader.addHeaderAlias("审核人(/)", "applyInfo");
            List<ImportInsExcelDTO> excelDTOList = excelReader.readAll(ImportInsExcelDTO.class);
            String errorMsg = ValidateUtil.valid(excelDTOList);
            /* 参数校验 */
            if (StrUtil.isNotEmpty(errorMsg)) {
                return CommonResponse.error(errorMsg);
            }
            for (ImportInsExcelDTO excelDTO : excelDTOList) {
                if (!InstructionTypeEnum.checkExcelType(excelDTO.getInsType())) {
                    return CommonResponse.error("存在错误的指令类型");
                }
                Long verifyId = userNameMap.get(excelDTO.getVerifyInfo());
                if (ObjectUtil.isNull(verifyId)) {
                    return CommonResponse.error(excelDTO.getInsCode() + " 存在错误的校对人" + excelDTO.getVerifyInfo());
                }
                excelDTO.setVerifyId(verifyId);
                for (String checkName : excelDTO.getApplyInfo().split("/")) {
                    Long applyId = userNameMap.get(checkName);
                    if (ObjectUtil.isNull(verifyId)) {
                        return CommonResponse.error(excelDTO.getInsCode() + " 存在错误的审核人" + checkName);
                    }
                    excelDTO.getApplyInfoList().add(new InstructionApplyInfoDTO(applyId));
                }
            }
            return CommonResponse.success(excelDTOList);
        } catch (Exception e) {
            return CommonResponse.error("导入失败");
        } finally {
            redisService.del(redisKey);
        }
    }

    @PostMapping("/getExcelTemplate")
    @SaCheckPermission(value = "insManagement:display")
    public void getExcelTemplate(@Param("satelliteId") Long satelliteId, HttpServletResponse response) {
        BSatellite satellite = satelliteService.getSatellite(satelliteId);
        if (ObjectUtil.isNull(satellite)) {
            log.error("模板不存在！！！");
            return;
        }
        // 设置标题
        try {
            List<SUser> userList = userService.lambdaQuery().select(SUser::getNickname).list();
            List<BInstructionGroup> groupList = instructionGroupService.lambdaQuery().select(BInstructionGroup::getCode, BInstructionGroup::getName).eq(BInstructionGroup::getSatelliteId, satelliteId).list();
            String headerName = "指令添加模板" + "_" + satellite.getCnName(),
                    fileName = headerName + ".xlsx",
                    filePath = ServiceUtil.util.getTempPath() + fileName,
                    nickName = userList.get(0).getNickname(),
                    groupInfo = groupList.get(0).showCode(),
                    groupInfoList = String.join(",", groupList.stream().map(BInstructionGroup::showCode).collect(Collectors.toList()));
            File tempFile = new File(filePath);
            if (!tempFile.exists()) {
                List<ImportInsExcelTemplateDTO> list = new ArrayList<>();
                list.add(new ImportInsExcelTemplateDTO(groupInfo, "A001", "AS001", "指令1", InstructionTypeEnum.INDIRECT_INSTRUCTION.getDesc(), "ABCDEF00", nickName, nickName));
                // 在内存操作，写到浏览器
                ExcelWriter writer = ExcelUtil.getWriter(false);
                // 自定义标题别名
                writer.addHeaderAlias("group", "分组");
                writer.addHeaderAlias("fileCode", "文件代号");
                writer.addHeaderAlias("insCode", "指令代号");
                writer.addHeaderAlias("insName", "指令名称");
                writer.addHeaderAlias("insType", "指令类型");
                writer.addHeaderAlias("insContent", "指令内容");
                writer.addHeaderAlias("verifyInfo", "校对人");
                writer.addHeaderAlias("applyInfo", "审核人(/)");

                excelTo255(writer, "nickNameList", userList.stream().map(SUser::getNickname).collect(Collectors.toList()), 1, 65535, 6, 6);
                excelTo255(writer, "groupInfoList", groupList.stream().map(BInstructionGroup::showCode).collect(Collectors.toList()), 1, 65535, 0, 0);

                writer.addSelect(new CellRangeAddressList(1, 65535, 4, 4), InstructionTypeEnum.INDIRECT_INSTRUCTION.getDesc(), InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK.getDesc(), InstructionTypeEnum.PROGRAM_CONTROL_DATA_BLOCK.getDesc());
                writer.getSheet().setColumnWidth(0, 256 * 15);
                writer.getSheet().setColumnWidth(1, 256 * 15);
                writer.getSheet().setColumnWidth(2, 256 * 15);
                writer.getSheet().setColumnWidth(3, 256 * 15);
                writer.getSheet().setColumnWidth(4, 256 * 15);
                writer.getSheet().setColumnWidth(5, 256 * 50);
                writer.getSheet().setColumnWidth(6, 256 * 10);
                writer.getSheet().setColumnWidth(7, 256 * 30);

                writer.write(list, true);
                writer.flush(new FileOutputStream(tempFile));
                writer.close();
            }
            /* 输出Excel字节流到页面， response为HttpServletResponse对象 */
            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-Disposition", "attachment;filename=" + URLEncoder.encode(fileName, "UTF-8"));
            response.setHeader("File-Name", URLEncoder.encode(fileName, "UTF-8"));
//            response.setHeader("Content-Disposition", "attachment;filename=" +  fileName);
//            response.setHeader("File-Name",  fileName);
            response.setHeader("Access-Control-Expose-Headers", "Content-Disposition,File-Name");
            ServletOutputStream outputStream = response.getOutputStream();
            outputStream.write(FileUtil.readBytes(tempFile));
            outputStream.close();
        } catch (Exception e) {
            e.printStackTrace();
            log.error("导出模板失败！！！");
        }
    }

    private void excelTo255(ExcelWriter writer, String sheetName, List<String> sheetData, int firstRow, int lastRow, int firstCol, int lastCol) {
        Workbook workbook = writer.getWorkbook();
        // 将下拉框数据放到新的sheet里，然后excle通过新的sheet数据加载下拉框数据
        Sheet hidden = workbook.createSheet(sheetName);
        // 创建单元格对象
        Cell cell = null;
        // 遍历我们上面的数组，将数据取出来放到新sheet的单元格中
        for (int i = 0, length = sheetData.size(); i < length; i++) {
            // 取出数组中的每个元素
            String name = sheetData.get(i);
            // 根据i创建相应的行对象（说明我们将会把每个元素单独放一行）
            Row row = hidden.createRow(i);
            // 创建每一行中的第一个单元格
            cell = row.createCell(0);
            // 然后将数组中的元素赋值给这个单元格
            cell.setCellValue(name);
        }
        // 创建名称，可被其他单元格引用
        Name namedCell = workbook.createName();
        namedCell.setNameName(sheetName);
        // 设置名称引用的公式
        namedCell.setRefersToFormula(sheetName + "!$A$1:$A$" + sheetData.size());
        // 加载数据,将名称为hidden的sheet中的数据转换为List形式
        DVConstraint constraint = DVConstraint.createFormulaListConstraint(sheetName);

        // 设置第一列的3-65534行为下拉列表
        // (3, 65534, 2, 2) ====> (起始行,结束行,起始列,结束列)
        CellRangeAddressList regions = new CellRangeAddressList(firstRow, lastRow, firstCol, lastCol);
        // 将设置下拉选的位置和数据的对应关系 绑定到一起
        DataValidation dataValidation = new HSSFDataValidation(regions, constraint);
        // 将第二个sheet设置为隐藏
        workbook.setSheetHidden(1, true);
        // 将数据赋给下拉列表
        workbook.getSheetAt(0).addValidationData(dataValidation);
    }

    @PostMapping("/importExcel")
    @SaCheckPermission(value = "insManagement:display")
    public void importExcel(@Valid @RequestBody ImportExcelConfig config, HttpServletResponse response) {
        String backendUrl = enumerateService.getValue("BACKEND_URL") + config.getReqUrl();
        Object httpResponse = HttpUtil.requestByGateway(HttpUtil.RequestType.POST_JSON, backendUrl, config.getReqPrams(), Object.class);
        if (ObjectUtil.isNotNull(httpResponse)) {
            CommonResponse<Object> responseInfo = (CommonResponse<Object>) httpResponse;
            String jsonData = JacksonUtil.toJsonString(responseInfo.getInfo());
            if (StrUtil.isNotEmpty(config.getDataFiled())) {
                JSONObject jsonObject = null;
                if (StrUtil.LEFT_BRACKET.equals(jsonData.substring(0, 1))) {
                    jsonObject = JSONArray.parseArray(jsonData).getJSONObject(0);
                } else {
                    jsonObject = JSONObject.parseObject(jsonData);
                }
                jsonData = jsonObject.getString(config.getDataFiled());
            }
            if (StrUtil.isNotEmpty(jsonData)) {
                ExcelUtils.transExcelFile(jsonData, config.getExcelCfgList(), config.getFileName(), ServiceUtil.util.getTempPath(), response);
            }
        }
    }

    @PostMapping("/excelBatchImport")
    @SaCheckPermission(value = "insManagement:display")
    public CommonResponse<List<ImportInsExcelDTO>> excelBatchImport(@Valid @RequestBody BatchSaveInsDTO saveInsDTO) {
        BSatellite satellite = satelliteService.getById(saveInsDTO.getSatelliteId());
        if (ObjectUtil.isNull(satellite)) {
            return CommonResponse.error("文件名未读取到卫星标识");
        }
        String redisKey = String.format("%s_%s_%s", "importExcel", satellite.getCnName(), StpUtil.getLoginIdAsLong());
        if (redisService.hasKey(redisKey)) {
            return CommonResponse.error("正在导入,请勿重复操作");
        }
        redisService.set(redisKey, Boolean.TRUE.toString());
        try {
            Map<String, Long> insGroupMap =
                    instructionGroupService.lambdaQuery().select(BInstructionGroup::getCode, BInstructionGroup::getName, BInstructionGroup::getId).eq(BInstructionGroup::getSatelliteId, saveInsDTO.getSatelliteId())
                            .list().stream().collect(Collectors.toMap(BInstructionGroup::showCode, BInstructionGroup::getId));
            /*重复校验，避免修改参数 */
            List<ImportInsExcelDTO> excelDTOList = saveInsDTO.getDataList();
            for (ImportInsExcelDTO excelDTO : excelDTOList) {
                if (!InstructionTypeEnum.checkExcelType(excelDTO.getInsType())) {
                    return CommonResponse.error("存在错误的指令类型");
                }
                if (ObjectUtil.isNull(excelDTO.getVerifyId())) {
                    return CommonResponse.error(excelDTO.getInsCode() + " 校对人必填");
                }
                if (CollectionUtil.isEmpty(excelDTO.getApplyInfoList())) {
                    return CommonResponse.error(excelDTO.getInsCode() + " 校对人必填");
                }
                if (!insGroupMap.containsKey(excelDTO.getGroup())) {
                    return CommonResponse.error("未知的分组，请先添加 " + excelDTO.getGroup());
                }
            }
            Long curUserId = StpUtil.getLoginIdAsLong();
            LocalDateTime now = LocalDateTime.now();
            Map<String, List<ImportInsExcelDTO>> satInsGroupMap = excelDTOList.stream().collect(Collectors.groupingBy(ImportInsExcelDTO::getGroup));
            List<BInstructionGroup> addGroupList = new ArrayList<>();
            List<BInstruction> addInsList = new ArrayList<>();
            List<SInstructionUpdateLog> addLogList = new ArrayList<>();
            satInsGroupMap.forEach((group, groupIns) -> {
                Long groupId = insGroupMap.get(group);
                groupIns.forEach(insExcelDTO -> {
                    BInstruction instruction = new BInstruction();
                    instruction.setId(IdUtil.getSnowflakeNextId());
                    instruction.setCode(insExcelDTO.getInsCode());
                    instruction.setName(insExcelDTO.getInsName());
                    instruction.setSatelliteId(satellite.getId());
                    instruction.setGroupId(groupId);
                    instruction.setStatus(InstructionAddStatusEnum.VERIFY);
                    instruction.setOperateType(OperateTypeEnum.ADD);
                    instruction.setIsDisable(Boolean.FALSE);
                    instruction.setContent(insExcelDTO.getInsContent());
                    instruction.setType(InstructionTypeEnum.getEnum(insExcelDTO.getInsType()));
                    instruction.setFileCode(insExcelDTO.getFileCode());
                    instruction.setUpdateTime(now);
                    addInsList.add(instruction);
                    SInstructionUpdateLog addLog = new SInstructionUpdateLog();
                    addLog.setInsStatus(instruction.getStatus());
                    addLog.setDescription("excel-导入");
                    addLog.setInsId(instruction.getId());
                    addLog.setOperateType(OperateTypeEnum.ADD);
                    addLog.setAfterInsInfo(JacksonUtil.toJsonString(instruction));
                    addLog.setCreateTime(now);
                    addLog.setInsId(instruction.getId());
                    addLog.setCreateUserId(curUserId);
                    instruction.setVerifyId(insExcelDTO.getVerifyId());
                    instruction.saveApplyInfoList(insExcelDTO.getApplyInfoList());
                    addLogList.add(addLog);
                });
            });
            instructionGroupService.saveBatch(addGroupList);
            instructionService.saveBatch(addInsList);
            instructionUpdateLogService.saveBatch(addLogList);
        } catch (Exception e) {
            log.error("导入失败", e);
            return CommonResponse.error("导入失败");
        } finally {
            redisService.del(redisKey);
        }
        return CommonResponse.success();
    }

    @PostMapping("/operateIns")
    @SaCheckPermission(value = "insManagement:approveIns")
    public CommonResponse<?> operateIns(@Valid @RequestBody OperateInsDTO dataDto) {
        Long curUserId = StpUtil.getLoginIdAsLong();
        dataDto.setLoginId(curUserId);
        List<BInstruction> instructionList = instructionService.getOperateInsList(dataDto);
        if (CollectionUtil.isEmpty(instructionList)
                || instructionList.size() != dataDto.getInsList().size()) {
            return CommonResponse.error("不存在可以操作的指令！请重新选择");
        }
        LocalDateTime now = LocalDateTime.now();
        // 批量状态设置
        setUserOperateInfo(instructionList, dataDto.getSuccess(), curUserId);
        List<BInstruction> batchUpdateInsList = new ArrayList<>();
        List<SInstructionUpdateLog> addLogList = new ArrayList<>();
        instructionList.forEach(bInstruction -> {
            switch (bInstruction.getStatus()) {
                case VERIFY_FAIL:
                    log.info("校验失败...{} ", bInstruction.getId());
                    normalOperate(batchUpdateInsList, addLogList, curUserId, now, bInstruction, InstructionAddStatusEnum.VERIFY_FAIL);
                    break;
                case APPLY:
                    log.info("校验成功...审核中{} ", bInstruction.getId());
                    normalOperate(curUserId, now, bInstruction, InstructionAddStatusEnum.APPLY, batchUpdateInsList, addLogList);
                    break;
                case APPLY_FAIL:
                    log.info("审核失败...{} ", bInstruction.getId());
                    normalOperate(curUserId, now, bInstruction, InstructionAddStatusEnum.APPLY_FAIL, batchUpdateInsList, addLogList);
                    break;
                case APPLY_SUCCESS:
                    log.info("审核成功...{} ", bInstruction.getId());
                    normalOperate(curUserId, now, bInstruction, InstructionAddStatusEnum.APPLY_SUCCESS, batchUpdateInsList, addLogList);
                    break;
                default:
                    log.error("暂不支持{} ", bInstruction.getId());
                    break;
            }
        });
        List<BInstruction> applyFinishList = instructionList.stream().filter(BInstruction::isApplyFinish).collect(Collectors.toList());
        if (CollectionUtil.isNotEmpty(applyFinishList)) {
            List<BInstruction> updateInsList = applyFinishList.stream().filter(item -> OperateTypeEnum.UPDATE.equals(item.getOperateType())).collect(Collectors.toList());
            List<BInstruction> addInsList = applyFinishList.stream().filter(item -> OperateTypeEnum.ADD.equals(item.getOperateType())).collect(Collectors.toList());
            List<BInstruction> removeInsList = applyFinishList.stream().filter(item -> OperateTypeEnum.DELETE.equals(item.getOperateType())).collect(Collectors.toList());
            List<BInstruction> disableInsList = applyFinishList.stream().filter(item -> OperateTypeEnum.DISABLE.equals(item.getOperateType())).collect(Collectors.toList());
            List<Long> batchRemoveInsList = new ArrayList<>();

            /* 删除 */
            if (CollectionUtil.isNotEmpty(removeInsList)) {
                removeInsList.forEach(instruction -> {
                    batchRemoveInsList.add(instruction.getId());
                    SInstructionUpdateLog addLog = new SInstructionUpdateLog();
                    addLog.setInsStatus(instruction.getStatus());
                    addLog.setInsId(instruction.getId());
                    addLog.setOperateType(OperateTypeEnum.DELETE);
                    addLog.setCreateTime(now);
                    addLog.setCreateUserId(curUserId);
                    SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.BASIC_TELEMETRY_PLAN_REMOVE, "审批-删除指令", instruction.getId(), curUserId);
                    ServiceUtil.util.rocketMQTemplate.syncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, JacksonUtil.toJsonString(log));
                    addLogList.add(addLog);
                });
                /* 清除缓存信息 */
                redisService.hDel(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTIONID_BINSTRUCTION, removeInsList.stream().map(item -> item.getId().toString()).collect(Collectors.toList()).toArray(new String[]{}));
            }
            if (CollectionUtil.isNotEmpty(disableInsList)) {
                disableInsList.forEach(instruction -> {
                    instruction.setStatus(InstructionAddStatusEnum.APPLY_SUCCESS);
                    instruction.setIsDisable(Boolean.TRUE);
                    batchUpdateInsList.add(instruction);
                    SInstructionUpdateLog addLog = new SInstructionUpdateLog();
                    addLog.setInsStatus(instruction.getStatus());
                    addLog.setInsId(instruction.getId());
                    addLog.setOperateType(instruction.getOperateType());
                    addLog.setCreateTime(now);
                    addLog.setCreateUserId(curUserId);
                    addLogList.add(addLog);
                });
                /* 清除缓存信息 */
                redisService.hDel(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTIONID_BINSTRUCTION, disableInsList.stream().map(item -> item.getId().toString()).collect(Collectors.toList()).toArray(new String[]{}));
            }

            if (CollectionUtil.isNotEmpty(updateInsList)) {
                List<Long> updateIdList = updateInsList.stream().map(item -> item.getId()).collect(Collectors.toList());
                Map<Long, SInstructionUpdateLog> updateLogMap = instructionUpdateLogService.getLastLogList(updateIdList, OperateTypeEnum.UPDATE).stream().collect(Collectors.toMap(SInstructionUpdateLog::getInsId, item -> item));
                updateInsList.forEach(instruction -> {
                    SInstructionUpdateLog updateLog = updateLogMap.get(instruction.getId());
                    BInstruction updateIns = JacksonUtil.parseObject(updateLog.getAfterInsInfo(), BInstruction.class);
                    updateIns.setId(instruction.getId());
                    updateIns.setStatus(InstructionAddStatusEnum.APPLY_SUCCESS);
                    updateIns.setUpdateTime(now);
                    updateIns.setApplyInfoList(instruction.getApplyInfoList());
                    SInstructionUpdateLog addLog = new SInstructionUpdateLog();
                    BeanUtil.copyProperties(updateLog, addLog);
                    addLog.setInsStatus(updateIns.getStatus());
                    addLog.setOperateType(instruction.getOperateType());
                    addLog.setCreateTime(now);
                    addLog.setInsId(updateIns.getId());
                    addLog.setCreateUserId(curUserId);
                    addLog.setId(null);
                    batchUpdateInsList.add(updateIns);
                    /* 添加缓存信息 */
                    redisService.hSet(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTIONID_BINSTRUCTION, instruction.getId().toString(), JacksonUtil.toJsonString(instruction));
                });
            }
            if (CollectionUtil.isNotEmpty(addInsList)) {
                addInsList.forEach(instruction -> {
                    /* 添加缓存信息 */
                    redisService.hSet(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTIONID_BINSTRUCTION, instruction.getId().toString(), JacksonUtil.toJsonString(instruction));
                });
            }
            if (CollectionUtil.isNotEmpty(batchRemoveInsList)) {
                instructionService.removeByIds(batchRemoveInsList);
            }
        }
        if (CollectionUtil.isNotEmpty(batchUpdateInsList)) {
            instructionService.updateBatchById(batchUpdateInsList);
        }
        addLogList.forEach(item -> {
            item.setDescription(dataDto.getDescription());
        });
        instructionUpdateLogService.saveBatch(addLogList);
        return CommonResponse.success();
    }

    private void setUserOperateInfo(List<BInstruction> instructionList, Boolean success, Long curUserId) {
        instructionList.forEach(bInstruction -> {
            if (InstructionAddStatusEnum.APPLY.equals(bInstruction.getStatus())) {
                InstructionAddStatusEnum statusEnum = success ? InstructionAddStatusEnum.APPLY_SUCCESS : InstructionAddStatusEnum.APPLY_FAIL;
                bInstruction.changeApplyStatus(curUserId, statusEnum);
                if (success && bInstruction.isApplyFinish()) {
                    bInstruction.setStatus(InstructionAddStatusEnum.APPLY_SUCCESS);
                } else if (!success) {
                    bInstruction.setStatus(InstructionAddStatusEnum.APPLY_FAIL);
                }
            } else {
                bInstruction.setStatus(success ? InstructionAddStatusEnum.APPLY : InstructionAddStatusEnum.VERIFY_FAIL);
            }

        });
    }

    @PostMapping("/disableIns")
    @SaCheckPermission(value = "insManagement:display")
    public CommonResponse<?> disableIns(@RequestParam("insList") List<Long> insList) {
        List<BInstruction> instructionList = instructionService.lambdaQuery()
                .in(BInstruction::getId, insList).eq(BInstruction::getStatus, InstructionAddStatusEnum.APPLY_SUCCESS.getStatus()).list();
        if (CollectionUtil.isEmpty(instructionList)
                || instructionList.size() != insList.size()) {
            return CommonResponse.error("存在[正在审核]的指令！请重新选择");
        }
        SUser user = ExtendedStpUtil.getUserInfo(StpUtil.getLoginIdAsLong());
        Long curUserId = user.getId();
        LocalDateTime now = LocalDateTime.now();
        String time = LocalDateTimeUtil.formatNormal(now);
        List<SInstructionUpdateLog> addLogList = new ArrayList<>();
        instructionList.forEach(instruction -> {
            instruction.setStatus(InstructionAddStatusEnum.VERIFY);
            instruction.setOperateType(OperateTypeEnum.DISABLE);
            SInstructionUpdateLog addLog = new SInstructionUpdateLog();
            addLog.setInsStatus(instruction.getStatus());
            addLog.setInsId(instruction.getId());
            addLog.setOperateType(instruction.getOperateType());
            addLog.setCreateTime(now);
            addLog.setCreateUserId(curUserId);
            addLogList.add(addLog);
        });
        instructionService.updateBatchById(instructionList);
        instructionUpdateLogService.saveBatch(addLogList);
        return CommonResponse.success();
    }

    private void normalOperate(Long curUserId, LocalDateTime now, BInstruction instruction, InstructionAddStatusEnum status, List<BInstruction> batchUpdateInsList, List<SInstructionUpdateLog> addLogList) {
        BInstruction updateIns = new BInstruction();
        updateIns.setId(instruction.getId());
        updateIns.setStatus(status);
        updateIns.saveApplyInfoList(instruction.getApplyInfoList());
        updateIns.setUpdateTime(now);
        batchUpdateInsList.add(updateIns);
        SInstructionUpdateLog addLog = new SInstructionUpdateLog();
        addLog.setInsStatus(updateIns.getStatus());
        addLog.setOperateType(instruction.getOperateType());
        addLog.setApplyInfo(instruction.applyInfoJson());
        addLog.setCreateTime(now);
        addLog.setInsId(updateIns.getId());
        addLog.setCreateUserId(curUserId);
        addLogList.add(addLog);
    }

    private void normalOperate(List<BInstruction> batchUpdateInsList, List<SInstructionUpdateLog> addLogList, Long curUserId, LocalDateTime now, BInstruction instruction, InstructionAddStatusEnum status) {
        normalOperate(curUserId, now, instruction, status, batchUpdateInsList, addLogList);
    }

    /**
     * 获取指令列表
     *
     * @return
     */
    @PostMapping("/getList")
    @SaCheckPermission(value = "insManagement:display")
    public CommonResponse<?> getList(@Valid @RequestBody QueryInsDTO query) {
        List<BInstruction> instructionGroupList = instructionService.lambdaQuery()
                .eq(ObjectUtil.isNotNull(query.getSatelliteId()), BInstruction::getSatelliteId, query.getSatelliteId())
                .in(CollectionUtil.isNotEmpty(query.getGroupIdList()), BInstruction::getGroupId, query.getGroupIdList())
                .eq(ObjectUtil.isNotNull(query.getStatus()), BInstruction::getStatus, query.getStatus())
                .eq(ObjectUtil.isNotNull(query.getType()), BInstruction::getType, query.getType())
                .orderByAsc(BInstruction::getCode).list();

        if (CollectionUtil.isNotEmpty(instructionGroupList) && query.isShowDetail()) {
            Map<Long, String> groupMap = instructionGroupService.lambdaQuery().in(BInstructionGroup::getId, instructionGroupList.stream().map(item -> item.getGroupId()).collect(Collectors.toSet())).list().stream().collect(Collectors.toMap(BInstructionGroup::getId, BInstructionGroup::showCode));
            Map<Long, String> satelliteNameMap = satelliteService.lambdaQuery().in(BSatellite::getId, instructionGroupList.stream().map(item -> item.getSatelliteId()).collect(Collectors.toSet())).list().stream()
                    .collect(Collectors.toMap(BSatellite::getId, BSatellite::getCnName));
            List<Long> updateIdList = instructionGroupList.stream().filter(item -> OperateTypeEnum.UPDATE.equals(item.getOperateType())).map(item -> item.getId()).collect(Collectors.toList());
            if (CollectionUtil.isNotEmpty(updateIdList)) {
                Map<Long, SInstructionUpdateLog> updateLogMap = instructionUpdateLogService.getLastLogList(updateIdList, OperateTypeEnum.UPDATE).stream().collect(Collectors.toMap(SInstructionUpdateLog::getInsId, item -> item));
                instructionGroupList.forEach(instruction -> {
                    instruction.setUpdateLog(updateLogMap.get(instruction.getId()));
                });
            }
            instructionGroupList.forEach(instruction -> {
                instruction.setGroupInfo(groupMap.get(instruction.getGroupId()));
                instruction.setSatelliteName(satelliteNameMap.get(instruction.getSatelliteId()));
                instruction.setStatusDesc(instruction.getStatus().getDesc());
                instruction.setTypeDesc(instruction.getType().getDesc());
            });
        }

        return CommonResponse.success(instructionGroupList);
    }

    /**
     * 获取指令列表(指令管理)
     *
     * @return
     */
    @PostMapping("/getManageList")
    @SaCheckPermission(value = "insManagement:display")
    public CommonResponse<?> getManageList(@Valid @RequestBody QueryInsDTO query) {
        Long loginId = StpUtil.getLoginIdAsLong();
        query.setLoginId(loginId);
        List<BInstruction> instructionGroupList = instructionService.getManageList(query);
        ;
        if (CollectionUtil.isNotEmpty(instructionGroupList)) {
            Map<Long, String> groupMap = instructionGroupService.lambdaQuery().in(BInstructionGroup::getId, instructionGroupList.stream().map(item -> item.getGroupId()).collect(Collectors.toSet())).list().stream().collect(Collectors.toMap(BInstructionGroup::getId, BInstructionGroup::showCode));
            Map<Long, String> satelliteNameMap = satelliteService.lambdaQuery().in(BSatellite::getId, instructionGroupList.stream().map(item -> item.getSatelliteId()).collect(Collectors.toSet())).list().stream()
                    .collect(Collectors.toMap(BSatellite::getId, BSatellite::getCnName));
            List<Long> updateIdList = instructionGroupList.stream().filter(item -> OperateTypeEnum.UPDATE.equals(item.getOperateType())).map(item -> item.getId()).collect(Collectors.toList());
            if (CollectionUtil.isNotEmpty(updateIdList)) {
                Map<Long, SInstructionUpdateLog> updateLogMap = instructionUpdateLogService.getLastLogList(updateIdList, OperateTypeEnum.UPDATE).stream().collect(Collectors.toMap(SInstructionUpdateLog::getInsId, item -> item));
                instructionGroupList.forEach(instruction -> {
                    instruction.setUpdateLog(updateLogMap.get(instruction.getId()));
                });
            }
            instructionGroupList.forEach(instruction -> {
                instruction.setGroupInfo(groupMap.get(instruction.getGroupId()));
                instruction.setSatelliteName(satelliteNameMap.get(instruction.getSatelliteId()));
                instruction.setStatusDesc(instruction.getStatus().getDesc());
                instruction.setTypeDesc(instruction.getType().getDesc());
            });
        }
        return CommonResponse.success(instructionGroupList);
    }

    @PostMapping("/remove")
    @SaCheckPermission(value = "insManagement:display")
    public CommonResponse<?> remove(@Param("insId") Long insId) {
        BInstruction instruction = instructionService.getById(insId);
        if (ObjectUtil.isNull(instruction)) {
            return CommonResponse.error("指令ID错误！！！");
        }
        if (InstructionAddStatusEnum.VERIFY.equals(instruction.getStatus())
                || InstructionAddStatusEnum.APPLY.equals(instruction.getStatus())) {
            return CommonResponse.error("存在未审批的指令，禁止删除");
        }
        /*  批量删除指令申请 */
        Long curUserId = StpUtil.getLoginIdAsLong();
        LocalDateTime now = LocalDateTime.now();
        SInstructionUpdateLog log = new SInstructionUpdateLog();
        log.setInsId(insId);
        log.setInsStatus(InstructionAddStatusEnum.VERIFY);
        log.setOperateType(OperateTypeEnum.DELETE);
        log.setCreateUserId(curUserId);
        log.setCreateTime(now);
        log.setDescription("删除申请");
        instructionService.lambdaUpdate()
                .set(BInstruction::getOperateType, OperateTypeEnum.DELETE)
                .set(BInstruction::getStatus, InstructionAddStatusEnum.VERIFY)
                .eq(BInstruction::getId, insId).update();
        instructionUpdateLogService.save(log);
        return CommonResponse.success();
    }


    /**
     * 获取指令日志列表
     *
     * @return
     */
    @PostMapping("/getInsLogList")
    @SaCheckPermission(value = "insManagement:display")
    public CommonResponse<?> getInsLogList(@Param("insId") Long insId) {
        List<SInstructionUpdateLog> instructionUpdateLogs = instructionUpdateLogService.lambdaQuery().eq(SInstructionUpdateLog::getInsId, insId).orderByAsc(SInstructionUpdateLog::getCreateTime).list();
        if (CollectionUtil.isNotEmpty(instructionUpdateLogs)) {
            Map<Long, SUser> userMap = userService.lambdaQuery().select(SUser::getId, SUser::getNickname, SUser::getUsername)
                    .in(SUser::getId, instructionUpdateLogs.stream().map(item -> item.getCreateUserId()).collect(Collectors.toSet())
                    ).list().stream().collect(Collectors.toMap(SUser::getId, item -> item));
            instructionUpdateLogs.forEach(item -> {
                item.setUserInfo(userMap.get(item.getCreateUserId()));
            });
        }
        return CommonResponse.success(instructionUpdateLogs);
    }


    /* 指令关联查询 */
    @PostMapping
    @RequestMapping("/joinParam")
    @SaCheckPermission(value = "关闭")
    public CommonResponse<PageDTO<InsLogJoinParamVO>> joinParam(@Valid @RequestBody InsJoinParamDTO query) {
        if (ObjectUtil.isNull(query.getEndTime())) {
            query.setEndTime(LocalDateTime.now());
        }
        if (ObjectUtil.isNull(query.getEndTime())) {
            query.setEndTime(query.getEndTime().minusDays(7));
        }
        return telemetryPlanInstructionService.joinParam(query);
    }

}