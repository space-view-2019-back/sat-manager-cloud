package com.ht.cloud.controller;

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
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.excel.ImportExcelConfig;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dto.ins.*;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.InstructionAddStatusEnum;
import com.ht.cloud.enums.InstructionTypeEnum;
import com.ht.cloud.enums.OperateTypeEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.annotations.Param;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.*;
import java.net.URLEncoder;
import java.time.LocalDateTime;
import java.util.ArrayList;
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
    private ISUserService userService;

    @Autowired
    private IRedisService redisService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IDEnumerateService enumerateService;

    @PostMapping("/saveOrUpdate")
    public CommonResponse<?> saveOrUpdate(@Valid @RequestBody SaveInsDTO dataDto) {
        SUser user = StpUtil.getUserInfo(StpUtil.getLoginIdAsLong());
        Long curUserId = user.getId();
        LocalDateTime now  = LocalDateTime.now();
        String time = LocalDateTimeUtil.formatNormal(now);
        boolean isAdd = ObjectUtil.isEmpty(dataDto.getId());
        SInstructionUpdateLog log  = new SInstructionUpdateLog();
        BInstruction instruction = null;
        if(isAdd){
            instruction = new BInstruction();
            log.setAfterInsInfo(JacksonUtil.toJsonString(dataDto));
            BeanUtil.copyProperties(dataDto,instruction);
            instruction.setOperateType(OperateTypeEnum.ADD);
            instruction.getUpdateInfoDTO().setAddUser(user.getNickname());
            instruction.getUpdateInfoDTO().setAddTime(time);
        }else{
            /* 校验通过后，才能更新修改内容 */
            instruction = instructionService.getById(dataDto.getId());
            if(ObjectUtil.isNull(instruction)){
                return CommonResponse.error("指令ID错误！！！");
            }
            if(InstructionAddStatusEnum.VERIFY.equals(instruction.getStatus())
                || InstructionAddStatusEnum.APPLY.equals(instruction.getStatus())){
                return CommonResponse.error("当前指令正在审核，禁止更新");
            }
            instruction.setOperateType(OperateTypeEnum.UPDATE);
            String beforeJson =JacksonUtil.toJsonString(instruction),afterJson = JacksonUtil.toJsonString(dataDto);
            String changeJson = JsonUtil.getChangeJson(beforeJson,afterJson);
            log.setAfterInsInfo(changeJson);
            log.setBeforeInsInfo(JacksonUtil.toJsonString(instruction));
            instruction.getUpdateInfoDTO().clearUpdateInfo();
            instruction.getUpdateInfoDTO().setUpdateUser(user.getNickname());
            instruction.getUpdateInfoDTO().setUpdateTime(time);
        }
        instruction.setStatus(InstructionAddStatusEnum.VERIFY);
        instruction.setUpdateInfo(JacksonUtil.toJsonString(instruction.getUpdateInfoDTO()));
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
    public CommonResponse<?> exportExcel(MultipartFile file) {
        String[] fileNames = null;
        try{
            fileNames =  file.getOriginalFilename().split("\\.")[0].split("_");
            if(fileNames.length != 2){
                return CommonResponse.error("请勿修改模板的文件名");
            }
        }catch (Exception e){
            log.info("文件名读取失败",e);
            return CommonResponse.error("请勿修改模板的文件名");
        }
        BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getCnName,fileNames[1]).last(SystemGlobalConstant.LAST_ONE).one();
        if(ObjectUtil.isNull(satellite)){
            return CommonResponse.error("文件名未读取到卫星标识");
        }
        String redisKey = String.format("%s_%s_%s","importExcel",satellite.getCnName(),StpUtil.getLoginIdAsLong());
        if(redisService.hasKey(redisKey)){
            return CommonResponse.error("正在导入,请勿重复操作");
        }
        redisService.set(redisKey,Boolean.TRUE.toString());
        try{
            InputStream in = file.getInputStream();
            ExcelReader excelReader= ExcelUtil.getReader(in);
            excelReader.addHeaderAlias("分组","group");
            excelReader.addHeaderAlias("文件代号","fileCode");
            excelReader.addHeaderAlias("指令代号","insCode");
            excelReader.addHeaderAlias("指令名称","insName");
            excelReader.addHeaderAlias("指令类型","insType");
            excelReader.addHeaderAlias("指令内容","insContent");
            List<ImportInsExcelDTO> excelDTOList = excelReader.readAll(ImportInsExcelDTO.class);
            String errorMsg = ValidateUtil.valid(excelDTOList);
            /* 参数校验 */
            if(StrUtil.isNotEmpty(errorMsg)){
                return CommonResponse.error(errorMsg);
            }
            for (ImportInsExcelDTO excelDTO: excelDTOList) {
                if(!InstructionTypeEnum.checkExcelType(excelDTO.getInsType())){
                    return CommonResponse.error("存在错误的指令类型");
                }
            }
            return CommonResponse.success(excelDTOList);
        }catch (Exception e){
            return CommonResponse.error("导入失败");
        }finally {
            redisService.del(redisKey);
        }
    }

    @PostMapping("/getExcelTemplate")
    public void getExcelTemplate(@Param("satelliteId") Long satelliteId, HttpServletResponse response) {
        BSatellite satellite = satelliteService.getSatellite(satelliteId);
        if(ObjectUtil.isNull(satellite)){
            log.error("模板不存在！！！");
            return;
        }
        //设置标题
        try {
            String  headerName = "指令添加模板"+"_"+satellite.getCnName(),
                    fileName = headerName+".xlsx",
                    filePath = ServiceUtil.serviceUtil.getTempPath() +fileName;
            File tempFile = new File(filePath);
            if(!tempFile.exists()){
                List<ImportInsExcelDTO> list= new ArrayList<>();
                list.add(new ImportInsExcelDTO("A-分组1","A001","AS001","指令1",InstructionTypeEnum.INDIRECT_INSTRUCTION.getDesc(),"ABCDEF00"));
                list.add(new ImportInsExcelDTO("A-分组2","A001","AS002","指令1",InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK.getDesc(),"ABCDEF00"));
                list.add(new ImportInsExcelDTO("A-分组3","A001","AS003","指令1",InstructionTypeEnum.PROGRAM_CONTROL_DATA_BLOCK.getDesc(),"ABCDEF00"));
                //在内存操作，写到浏览器
                ExcelWriter writer = ExcelUtil.getWriter(false);
                //自定义标题别名
                writer.addHeaderAlias("group","分组");
                writer.addHeaderAlias("fileCode","文件代号");
                writer.addHeaderAlias("insCode","指令代号");
                writer.addHeaderAlias("insName","指令名称");
                writer.addHeaderAlias("insType","指令类型");
                writer.addHeaderAlias("insContent","指令内容");
                writer.write(list,true);
                writer.flush(new FileOutputStream(tempFile));
                writer.close();
            }
            /* 输出Excel字节流到页面， response为HttpServletResponse对象 */
            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-Disposition", "attachment;filename=" +  URLEncoder.encode(fileName, "UTF-8"));
            response.setHeader("File-Name",  URLEncoder.encode(fileName, "UTF-8"));
//            response.setHeader("Content-Disposition", "attachment;filename=" +  fileName);
//            response.setHeader("File-Name",  fileName);
            response.setHeader("Access-Control-Expose-Headers", "Content-Disposition,File-Name");
            ServletOutputStream outputStream= response.getOutputStream();
            outputStream.write(FileUtil.readBytes(tempFile));
            outputStream.close();
        } catch (Exception e) {
            e.printStackTrace();
            log.error("导出模板失败！！！");
        }
    }

    @PostMapping("/importExcel")
    public void importExcel(@Valid @RequestBody ImportExcelConfig config, HttpServletResponse response) {
        String backendUrl = enumerateService.getValue("BACKEND_URL") + config.getReqUrl();
        Object httpResponse =  HttpUtil.requestByGateway(HttpUtil.RequestType.POST_JSON,backendUrl,config.getReqPrams(),Object.class);
        if(ObjectUtil.isNotNull(httpResponse)){
            CommonResponse<Object> responseInfo = (CommonResponse<Object>)httpResponse;
            String jsonData = JacksonUtil.toJsonString(responseInfo.getInfo());
            if(StrUtil.isNotEmpty(config.getDataFiled())){
                JSONObject jsonObject = null;
                if(StrUtil.LEFT_BRACKET.equals(jsonData.substring(0,1))){
                    jsonObject = JSONArray.parseArray(jsonData).getJSONObject(0);
                }else{
                    jsonObject = JSONObject.parseObject(jsonData);
                }
                jsonData = jsonObject.getString(config.getDataFiled());
            }
            if(StrUtil.isNotEmpty(jsonData)){
                ExcelUtils.transExcelFile(jsonData,config.getExcelCfgList(),config.getFileName(),ServiceUtil.serviceUtil.getTempPath(),response);
            }
        }
    }

    @PostMapping("/excelBatchImport")
    public CommonResponse<List<ImportInsExcelDTO>> excelBatchImport(@Valid @RequestBody BatchSaveInsDTO saveInsDTO) {
        BSatellite satellite = satelliteService.getById(saveInsDTO.getSatelliteId());
        if(ObjectUtil.isNull(satellite)){
            return CommonResponse.error("文件名未读取到卫星标识");
        }
        String redisKey = String.format("%s_%s_%s","importExcel",satellite.getCnName(),StpUtil.getLoginIdAsLong());
        if(redisService.hasKey(redisKey)){
            return CommonResponse.error("正在导入,请勿重复操作");
        }
        redisService.set(redisKey,Boolean.TRUE.toString());
        try{
            /*重复校验，避免修改参数 */
            List<ImportInsExcelDTO> excelDTOList = saveInsDTO.getDataList();
            for (ImportInsExcelDTO excelDTO: excelDTOList) {
                if(!InstructionTypeEnum.checkExcelType(excelDTO.getInsType())){
                    return CommonResponse.error("存在错误的指令类型");
                }
            }
            Long curUserId = StpUtil.getLoginIdAsLong();
            LocalDateTime now  = LocalDateTime.now();
            Map<String,List<ImportInsExcelDTO>>  satInsGroupMap =   excelDTOList.stream().collect(Collectors.groupingBy(ImportInsExcelDTO::getGroup));
            List<BInstructionGroup> addGroupList = new ArrayList<>();
            List<BInstruction> addInsList = new ArrayList<>();
            List<SInstructionUpdateLog> addLogList = new ArrayList<>();
            satInsGroupMap.forEach((category,groupIns)->{
                BInstructionGroup instructionGroup =  new BInstructionGroup();
                String[] catInfos = category.split("-");
                instructionGroup.setCode(catInfos[0]);
                instructionGroup.setName("-"+catInfos[1]);
                instructionGroup.setSatelliteId(satellite.getId());
                BInstructionGroup dbInstructionGroup  = instructionGroupService.lambdaQuery().eq(BInstructionGroup::getSatelliteId,instructionGroup.getSatelliteId())
                        .eq(BInstructionGroup::getCode,instructionGroup.getCode())
                        .eq(BInstructionGroup::getName,instructionGroup.getName()).last(SystemGlobalConstant.LAST_ONE).one();
                if(ObjectUtil.isNotNull(dbInstructionGroup)){
                    instructionGroup = dbInstructionGroup;
                }else{
                    instructionGroup.setDescription("Excel导入");
                    instructionGroup.setCreateUserId(0L);
                    instructionGroup.setCreateTime(LocalDateTime.now());
                    instructionGroup.setId(IdUtil.getSnowflakeNextId());
                    addGroupList.add(instructionGroup);
                }
                BInstructionGroup curInsGroup = instructionGroup;
                groupIns.forEach(insExcelDTO->{
                    BInstruction instruction = new BInstruction();
                    instruction.setId(IdUtil.getSnowflakeNextId());
                    instruction.setCode(insExcelDTO.getInsCode());
                    instruction.setName(insExcelDTO.getInsName());
                    instruction.setSatelliteId(satellite.getId());
                    instruction.setGroupId(curInsGroup.getId());
                    instruction.setStatus(InstructionAddStatusEnum.VERIFY);
                    instruction.setOperateType(OperateTypeEnum.ADD);
                    instruction.setIsDisable(Boolean.FALSE);
                    instruction.setContent(insExcelDTO.getInsContent());
                    instruction.setType(InstructionTypeEnum.getEnum(insExcelDTO.getInsType()));
                    instruction.setFileCode(insExcelDTO.getFileCode());
                    addInsList.add(instruction);
                    SInstructionUpdateLog addLog =  new SInstructionUpdateLog();
                    addLog.setInsStatus(instruction.getStatus());
                    addLog.setDescription(curInsGroup.getDescription());
                    addLog.setInsId(instruction.getId());
                    addLog.setOperateType(OperateTypeEnum.ADD);
                    addLog.setAfterInsInfo(JacksonUtil.toJsonString(instruction));
                    addLog.setCreateTime(now);
                    addLog.setInsId(instruction.getId());
                    addLog.setCreateUserId(curUserId);
                    addLogList.add(addLog);
                });
            });
            instructionGroupService.saveBatch(addGroupList);
            instructionService.saveBatch(addInsList);
            instructionUpdateLogService.saveBatch(addLogList);
        }catch (Exception e){
            log.error("导入失败",e);
            return CommonResponse.error("导入失败");
        }finally {
            redisService.del(redisKey);
        }
        return CommonResponse.success();
    }

    @PostMapping("/operateIns")
    public CommonResponse<?> operateIns(@Valid @RequestBody OperateInsDTO dataDto) {
        List<BInstruction> instructionList = instructionService.lambdaQuery()
                .in(BInstruction::getId,dataDto.getInsList()).eq(BInstruction::getStatus,dataDto.getStatus().getBeforeStatus()).list();
        if(CollectionUtil.isEmpty(instructionList)){
            return CommonResponse.error("不存在可以操作的指令！请重新选择");
        }
        SUser user = StpUtil.getUserInfo(StpUtil.getLoginIdAsLong());
        Long curUserId = user.getId();
        LocalDateTime now  = LocalDateTime.now();
        String time = LocalDateTimeUtil.formatNormal(now);
        if(InstructionAddStatusEnum.VERIFY.equals(dataDto.getStatus())){
            return CommonResponse.error("暂不支持");
        }
        setUpdateInfo(user.getNickname(),time,instructionList,dataDto.getStatus());
        switch (dataDto.getStatus()){
            case VERIFY_FAIL:
                log.info("校验失败...");
                normalOperate(curUserId,now,instructionList,InstructionAddStatusEnum.VERIFY_FAIL);
                break;
            case APPLY:
                log.info("校验成功...审核中");
                verify(curUserId,now,instructionList);
                break;
            case APPLY_FAIL:
                log.info("审核失败...");
                verifyFail(curUserId,now,instructionList);
                break;
            case APPLY_SUCCESS:
                log.info("审核成功...");
                verifySuccess(curUserId,now,instructionList);;
                break;
            default:
                return CommonResponse.error("暂不支持");
        }
        return CommonResponse.success();
    }

    @PostMapping("/disableIns")
    public CommonResponse<?> disableIns( @RequestParam("insList") List<Long> insList ) {
        List<BInstruction> instructionList = instructionService.lambdaQuery()
                .in(BInstruction::getId,insList).eq(BInstruction::getStatus,InstructionAddStatusEnum.APPLY_SUCCESS.getStatus()).list();
        if(CollectionUtil.isEmpty(instructionList)){
            return CommonResponse.error("不存在可以操作的指令！请重新选择");
        }
        SUser user = StpUtil.getUserInfo(StpUtil.getLoginIdAsLong());
        Long curUserId = user.getId();
        LocalDateTime now  = LocalDateTime.now();
        String time = LocalDateTimeUtil.formatNormal(now);
        List<SInstructionUpdateLog> addLogList = new ArrayList<>();
        instructionList.forEach(instruction->{
            instruction.setStatus(InstructionAddStatusEnum.VERIFY);
            instruction.setOperateType(OperateTypeEnum.DISABLE);
            instruction.getUpdateInfoDTO().setUpdateUser(user.getNickname());
            instruction.getUpdateInfoDTO().setUpdateTime(time);
            instruction.setUpdateInfo(JacksonUtil.toJsonString(instruction.getUpdateInfoDTO()));
            SInstructionUpdateLog addLog =  new SInstructionUpdateLog();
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

    private void verify(Long curUserId, LocalDateTime now, List<BInstruction> instructionList) {
        List<BInstruction>  updateInsList = instructionList.stream().filter(item-> OperateTypeEnum.UPDATE.equals(item.getOperateType())).collect(Collectors.toList());
        List<BInstruction>  otherInsList = instructionList.stream().filter(item-> !OperateTypeEnum.UPDATE.equals(item.getOperateType())).collect(Collectors.toList());
//        List<BInstruction>  removeInsList = instructionList.stream().filter(item-> OperateTypeEnum.DELETE.equals(item.getOperateType())).collect(Collectors.toList());
        List<BInstruction> batchUpdateInsList = new ArrayList<>();
        List<SInstructionUpdateLog> addLogList = new ArrayList<>();
        /* 更新数据库的值，并记录更新记录，后面回滚可能会用上 */
        if(CollectionUtil.isNotEmpty(updateInsList)){
            List<Long> updateIdList =  updateInsList.stream().map(item->item.getId()).collect(Collectors.toList());
            Map<Long,SInstructionUpdateLog> updateLogMap =  instructionUpdateLogService.getLastLogList(updateIdList).stream().collect(Collectors.toMap(SInstructionUpdateLog::getInsId,item->item));
            updateInsList.forEach(instruction->{
                SInstructionUpdateLog updateLog =  updateLogMap.get(instruction.getId());
                BInstruction updateIns = JacksonUtil.parseObject(updateLog.getAfterInsInfo(),BInstruction.class);
                updateIns.setId(instruction.getId());
                updateIns.setStatus(InstructionAddStatusEnum.APPLY);
                batchUpdateInsList.add(updateIns);
                SInstructionUpdateLog addLog =  new SInstructionUpdateLog();
                BeanUtil.copyProperties(updateLog,addLog);
                addLog.setInsStatus(updateIns.getStatus());
                String afterJson = JacksonUtil.toJsonString(updateIns),beforeJson = JacksonUtil.toJsonString(instruction);
                String changeJson = JsonUtil.getChangeJson(beforeJson,afterJson);
                addLog.setAfterInsInfo(changeJson);
                addLog.setBeforeInsInfo(beforeJson);
                addLog.setOperateType(instruction.getOperateType());
                addLog.setCreateTime(now);
                addLog.setInsId(updateIns.getId());
                addLog.setCreateUserId(curUserId);
                addLog.setId(null);
                addLogList.add(addLog);
            });
        }
        normalOperate(curUserId,now,otherInsList,InstructionAddStatusEnum.APPLY,batchUpdateInsList,addLogList);
        instructionService.updateBatchById(batchUpdateInsList);
        instructionUpdateLogService.saveBatch(addLogList);
    }

    private void verifySuccess(Long curUserId, LocalDateTime now, List<BInstruction> instructionList) {
        List<BInstruction>  updateInsList = instructionList.stream().filter(item-> OperateTypeEnum.UPDATE.equals(item.getOperateType())).collect(Collectors.toList());
        List<BInstruction>  addInsList = instructionList.stream().filter(item-> OperateTypeEnum.ADD.equals(item.getOperateType())).collect(Collectors.toList());
        List<BInstruction>  removeInsList = instructionList.stream().filter(item-> OperateTypeEnum.DELETE.equals(item.getOperateType())).collect(Collectors.toList());
        List<BInstruction>  disableInsList = instructionList.stream().filter(item-> OperateTypeEnum.DISABLE.equals(item.getOperateType())).collect(Collectors.toList());

        List<BInstruction> batchUpdateInsList = new ArrayList<>();
        List<SInstructionUpdateLog> addLogList = new ArrayList<>();
        /* 物理删除 */
        if(CollectionUtil.isNotEmpty(removeInsList)){
            removeInsList.forEach(instruction->{
                instruction.setStatus(InstructionAddStatusEnum.APPLY_SUCCESS);
                instruction.setDelete(Boolean.TRUE);
                batchUpdateInsList.add(instruction);
                SInstructionUpdateLog addLog =  new SInstructionUpdateLog();
                addLog.setInsStatus(instruction.getStatus());
                addLog.setInsId(instruction.getId());
                addLog.setOperateType(OperateTypeEnum.DELETE);
                addLog.setCreateTime(now);
                addLog.setCreateUserId(curUserId);
                addLogList.add(addLog);
            });
            /* 清除缓存信息 */
            redisService.hDel(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTIONID_BINSTRUCTION, removeInsList.stream().map(item->item.getId().toString()).collect(Collectors.toList()).toArray(new String[]{}));
        }
        if(CollectionUtil.isNotEmpty(disableInsList)){
            disableInsList.forEach(instruction->{
                instruction.setStatus(InstructionAddStatusEnum.APPLY_SUCCESS);
                instruction.setIsDisable(Boolean.TRUE);
                batchUpdateInsList.add(instruction);
                SInstructionUpdateLog addLog =  new SInstructionUpdateLog();
                addLog.setInsStatus(instruction.getStatus());
                addLog.setInsId(instruction.getId());
                addLog.setOperateType(instruction.getOperateType());
                addLog.setCreateTime(now);
                addLog.setCreateUserId(curUserId);
                addLogList.add(addLog);
            });
            /* 清除缓存信息 */
            redisService.hDel(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTIONID_BINSTRUCTION, disableInsList.stream().map(item->item.getId().toString()).collect(Collectors.toList()).toArray(new String[]{}));
        }

        if(CollectionUtil.isNotEmpty(updateInsList)){
            updateInsList.forEach(instruction->{
                /* 添加缓存信息 */
                redisService.hSet(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTIONID_BINSTRUCTION,instruction.getId().toString(),JacksonUtil.toJsonString(instruction));
            });
        }

        if(CollectionUtil.isNotEmpty(addInsList)){
            addInsList.forEach(instruction->{
                /* 添加缓存信息 */
                redisService.hSet(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTIONID_BINSTRUCTION,instruction.getId().toString(),JacksonUtil.toJsonString(instruction));
            });
        }

        normalOperate(curUserId,now,updateInsList,InstructionAddStatusEnum.APPLY_SUCCESS,batchUpdateInsList,addLogList);
        normalOperate(curUserId,now,addInsList,InstructionAddStatusEnum.APPLY_SUCCESS,batchUpdateInsList,addLogList);
        instructionService.updateBatchById(batchUpdateInsList);
        instructionUpdateLogService.saveBatch(addLogList);
    }

    private void verifyFail(Long curUserId, LocalDateTime now, List<BInstruction> instructionList) {
        List<BInstruction>  updateInsList = instructionList.stream().filter(item-> OperateTypeEnum.UPDATE.equals(item.getOperateType())).collect(Collectors.toList());
        List<BInstruction>  otherInsList = instructionList.stream().filter(item-> !OperateTypeEnum.UPDATE.equals(item.getOperateType())).collect(Collectors.toList());
//        List<BInstruction>  removeInsList = instructionList.stream().filter(item-> OperateTypeEnum.DELETE.equals(item.getOperateType())).collect(Collectors.toList());
        List<BInstruction> batchUpdateInsList = new ArrayList<>();
        List<SInstructionUpdateLog> addLogList = new ArrayList<>();
        /* 审核拒绝，直接回滚 */
        if(CollectionUtil.isNotEmpty(updateInsList)){
            List<Long> updateIdList =  updateInsList.stream().map(item->item.getId()).collect(Collectors.toList());
            Map<Long,SInstructionUpdateLog> updateLogMap =  instructionUpdateLogService.getLastLogList(updateIdList).stream().collect(Collectors.toMap(SInstructionUpdateLog::getInsId,item->item));
            updateInsList.forEach(instruction->{
                SInstructionUpdateLog updateLog =  updateLogMap.get(instruction.getId());
                BInstruction updateIns = JacksonUtil.parseObject(updateLog.getAfterInsInfo(),BInstruction.class);
                updateIns.setId(instruction.getId());
                updateIns.setStatus(InstructionAddStatusEnum.APPLY_FAIL);
                batchUpdateInsList.add(updateIns);
                SInstructionUpdateLog addLog =  new SInstructionUpdateLog();
                BeanUtil.copyProperties(updateLog,addLog);
                addLog.setInsStatus(updateIns.getStatus());
                String afterJson = JacksonUtil.toJsonString(updateIns),beforeJson = JacksonUtil.toJsonString(instruction);
                String changeJson = JsonUtil.getChangeJson(beforeJson,afterJson);
                addLog.setAfterInsInfo(changeJson);
                addLog.setBeforeInsInfo(beforeJson);
                addLog.setCreateTime(now);
                addLog.setInsId(updateIns.getId());
                addLog.setCreateUserId(curUserId);
                addLogList.add(addLog);
            });
        }
        normalOperate(curUserId,now,otherInsList,InstructionAddStatusEnum.APPLY_FAIL,batchUpdateInsList,addLogList);
//        normalOperate(curUserId,now,removeInsList,InstructionAddStatusEnum.APPLY_FAIL,batchUpdateInsList,addLogList);
        instructionService.updateBatchById(batchUpdateInsList);
        instructionUpdateLogService.saveBatch(addLogList);
    }

    private void normalOperate(Long curUserId, LocalDateTime now, List<BInstruction> instructionList,InstructionAddStatusEnum status,List<BInstruction> batchUpdateInsList,List<SInstructionUpdateLog> addLogList) {
        if(CollectionUtil.isNotEmpty(instructionList)){
            instructionList.forEach(instruction->{
                BInstruction updateIns = new BInstruction();
                updateIns.setId(instruction.getId());
                updateIns.setStatus(status);
                batchUpdateInsList.add(updateIns);
                SInstructionUpdateLog addLog =  new SInstructionUpdateLog();
                addLog.setInsStatus(updateIns.getStatus());
                addLog.setOperateType(instruction.getOperateType());
                addLog.setCreateTime(now);
                addLog.setInsId(updateIns.getId());
                addLog.setCreateUserId(curUserId);
                addLogList.add(addLog);
            });
        }
    }

    private void normalOperate(Long curUserId, LocalDateTime now, List<BInstruction> instructionList,InstructionAddStatusEnum status) {
        List<BInstruction> batchUpdateInsList = new ArrayList<>();
        List<SInstructionUpdateLog> addLogList = new ArrayList<>();
        normalOperate(curUserId,now,instructionList,status,batchUpdateInsList,addLogList);
        instructionService.updateBatchById(batchUpdateInsList);
        instructionUpdateLogService.saveBatch(addLogList);
    }

    private void setUpdateInfo(String user, String time, List<BInstruction> instructionList,InstructionAddStatusEnum status) {
        if(CollectionUtil.isNotEmpty(instructionList)){
            instructionList.forEach(instruction->{
                if(InstructionAddStatusEnum.VERIFY_FAIL.equals(status)
                    || InstructionAddStatusEnum.APPLY.equals(status)){
                    instruction.getUpdateInfoDTO().setApplyUser(user);
                    instruction.getUpdateInfoDTO().setApplyTime(time);
                }else{
                    instruction.getUpdateInfoDTO().setVerifyUser(user);
                    instruction.getUpdateInfoDTO().setUpdateTime(time);
                }
                instruction.setUpdateInfo(JacksonUtil.toJsonString(instruction.getUpdateInfoDTO()));
            });
        }
    }

    /**
     * 获取指令列表
     * @return
     */
    @PostMapping("/getList")
    public CommonResponse<?> getList(@Valid @RequestBody QueryInsDTO query) {
        List<BInstruction> instructionGroupList = instructionService.lambdaQuery()
                .in(CollectionUtil.isNotEmpty(query.getGroupIdList()),BInstruction::getGroupId,query.getGroupIdList())
                .eq(ObjectUtil.isNotNull(query.getStatus()),BInstruction::getStatus,query.getStatus())
                .eq(ObjectUtil.isNotNull(query.getSatelliteId()),BInstruction::getSatelliteId,query.getSatelliteId())
                .eq(ObjectUtil.isNotNull(query.getType()),BInstruction::getType,query.getType())
                .eq(BInstruction::isDelete,false)
                .orderByAsc(BInstruction::getCode).list();
        if(CollectionUtil.isNotEmpty(instructionGroupList)){
            Map<Long,String>  groupMap = instructionGroupService.lambdaQuery().in(BInstructionGroup::getId,instructionGroupList.stream().map(item->item.getGroupId()).collect(Collectors.toSet())).list().stream().collect(Collectors.toMap(BInstructionGroup::getId,BInstructionGroup::showCode));
            Map<Long,String>  satelliteNameMap = satelliteService.lambdaQuery().in(BSatellite::getId,instructionGroupList.stream().map(item->item.getSatelliteId()).collect(Collectors.toSet())).list().stream()
                    .collect(Collectors.toMap(BSatellite::getId,BSatellite::getCnName));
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
    public CommonResponse<?> remove(@Param("insId") Long insId) {
        BInstruction instruction = instructionService.getById(insId);
        if(ObjectUtil.isNull(instruction)){
            return CommonResponse.error("指令ID错误！！！");
        }
        if(InstructionAddStatusEnum.VERIFY.equals(instruction.getStatus())
                || InstructionAddStatusEnum.APPLY.equals(instruction.getStatus())){
            return CommonResponse.error("存在未审批的指令，禁止删除");
        }
        /*  批量删除指令申请 */
        Long curUserId = StpUtil.getLoginIdAsLong();
        LocalDateTime now  = LocalDateTime.now();
        SInstructionUpdateLog log  = new SInstructionUpdateLog();
        log.setInsId(insId);
        log.setInsStatus(InstructionAddStatusEnum.VERIFY);
        log.setOperateType(OperateTypeEnum.DELETE);
        log.setCreateUserId(curUserId);
        log.setCreateTime(now);
        log.setDescription("删除申请");
        instructionService.lambdaUpdate()
                .set(BInstruction::getOperateType,OperateTypeEnum.DELETE)
                .set(BInstruction::getStatus,InstructionAddStatusEnum.VERIFY)
                .eq(BInstruction::getId, insId).update();
        instructionUpdateLogService.save(log);
        return CommonResponse.success();
    }


    /**
     * 获取指令日志列表
     * @return
     */
    @PostMapping("/getInsLogList")
    public CommonResponse<?> getInsLogList(@Param("insId") Long insId) {
        List<SInstructionUpdateLog> instructionUpdateLogs = instructionUpdateLogService.lambdaQuery().eq(SInstructionUpdateLog::getInsId, insId).orderByAsc(SInstructionUpdateLog::getCreateTime).list();
        if (CollectionUtil.isNotEmpty(instructionUpdateLogs)) {
            Map<Long, SUser> userMap = userService.lambdaQuery().select(SUser::getId, SUser::getNickname, SUser::getUsername)
                    .in(SUser::getId, instructionUpdateLogs.stream().map(item -> item.getCreateUserId()).collect(Collectors.toSet())
                    ).list().stream().collect(Collectors.toMap(SUser::getId, item -> item));
            instructionUpdateLogs.forEach(item->{
                item.setUserInfo(userMap.get(item.getCreateUserId()));
            });
        }
        return CommonResponse.success(instructionUpdateLogs);
    }

}