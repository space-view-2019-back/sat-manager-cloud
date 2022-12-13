package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.poi.excel.ExcelReader;
import cn.hutool.poi.excel.ExcelUtil;
import com.alibaba.nacos.client.naming.utils.CollectionUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.*;
import com.ht.cloud.bo.instruction.InstructionFactory;
import com.ht.cloud.bo.instruction.QueueCacheInfo;
import com.ht.cloud.bo.instruction.UploadInstruction;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dto.BlindInstructionInfoDTO;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.*;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.sender.InstructionSendCenter;
import com.ht.cloud.sender.InstructionSendThread;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.SatBasicFeignService;
import com.ht.cloud.service.feign.SatHealthMonitorFeignService;
import com.ht.cloud.utils.*;
import com.ht.cloud.vo.InsertInsCustomBlockVo;
import com.ht.cloud.vo.InsertInstructionVo;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-25
 **/

@RestController
@Slf4j
@RequestMapping("/instruction")
public class InstructionController {
    @Autowired
    public ISTelemetryPlanQueueLogService telemetryPlanQueueLogService;
    @Autowired
    public IRedisService redisService;
    @Autowired
    public IBWatchRuleService watchRuleService;
    @Autowired
    public SatHealthMonitorFeignService healthMonitorFeignService;
    @Autowired
    private SatBasicFeignService satBasicFeignService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IBInstructionService instructionService;
    @Autowired
    private IRTelemetryPlanInstructionService telemetryPlanInstructionService;

    /**
     * 显示指令ID包装内容
     */
    @RequestMapping(value = "/showInsContent")
    public CommonResponse<Object> showInsContent(@RequestParam("insIds") List<Long> insIds) {
        if (null == insIds || insIds.isEmpty()) {
            return CommonResponse.error("ID集合不能为空");
        }
        Map<Long, BInstruction> dbIns = new HashMap<>();
        instructionService.lambdaQuery().in(BInstruction::getId, insIds)
                .eq(BInstruction::getIsDisable, false).list().forEach(item -> {
                    dbIns.put(item.getId(), item);
                });
        CountDownLatch countDownLatch = new CountDownLatch(insIds.size());
        for (Long insId : insIds) {
            BInstruction ins = dbIns.get(insId);
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                try {
                    CommonResponse<String> generateRet = generateInstructionBlock(ins.getSatelliteId(), ins.getContent(), ins.getType());
                    ins.setContentBlock(generateRet.getInfo());
                } catch (Exception e) {
                    log.error(e.getMessage(), e);
                } finally {
                    countDownLatch.countDown();
                }
            });
        }
        try {
            countDownLatch.await();
        } catch (Exception e) {
            log.error(e.getMessage(), e);
        }
        List<BInstruction> ret = new ArrayList<>();
        for (Long insId : insIds) {
            ret.add(dbIns.get(insId));
        }
        return CommonResponse.success(ret);
    }

    /**
     * 根据卫星ID查询可用的指令分组
     *
     * @param satelliteId 卫星id
     * @return 返回key-指令类型 value-指令List的Map
     */
    @RequestMapping(value = "/queryInstructionGroupBySatelliteId")
    public CommonResponse<Object> queryInstructionGroupBySatelliteId(Long satelliteId) {
        Map<String, List<BInstruction>> insMap = instructionService.lambdaQuery().
                eq(BInstruction::getSatelliteId, satelliteId).
                orderByAsc(BInstruction::getCategory, BInstruction::getCode).
                list().stream().collect(Collectors.groupingBy(BInstruction::getCategory));

        /* 对Map进行排序 */
        Map<String, List<BInstruction>> sortedInsMap = new LinkedHashMap<>();
        insMap.entrySet()
                .stream()
                .sorted(Map.Entry.comparingByKey())
                .forEachOrdered(e -> sortedInsMap.put(e.getKey(), e.getValue()));
        return CommonResponse.success(sortedInsMap);
    }

    /**
     * 根据卫星ID包装指令内容
     *
     * @param satelliteId 卫星id
     * @param content     待包装的指令内容
     * @param insType     指令类型
     * @return 包装好的指令内容
     */
    @RequestMapping(value = "/generateInstruction")
    public CommonResponse<String> generateInstruction(Long satelliteId, String content, Integer insType) {
        String insInfo = instructionService.generateInstruction(satelliteId, content, InstructionTypeEnum.getEnum(insType));
        if (StringUtils.isEmpty(insInfo)) {
            return CommonResponse.error("generateInstruction 参数错误");
        }
        return CommonResponse.success(insInfo);
    }


    private CommonResponse<String> generateInstructionBlock(Long satelliteId, String content, InstructionTypeEnum insTypeEnum) {
        InstructionFactory instructionFactory = new InstructionFactory(satelliteId);
        switch (insTypeEnum) {
            //直接指令
            case DIRECT_INSTRUCTION:
                return CommonResponse.success(instructionFactory.generateDirectInstructionFrame(content));
            //间接指令
            case INDIRECT_INSTRUCTION:
                return CommonResponse.success(instructionFactory.generateIndirectInstructionBlock(content));
            //程控数据块  程控指令块
            default:
                break;
        }
        return CommonResponse.error("generateInstructionBlock 参数错误");
    }

    /**
     * 获取卫星间接指令
     */
    @RequestMapping(value = "/getIndirectInstruction")
    public CommonResponse<Object> getIndirectInstruction(Long satelliteId) {
        List<BInstruction> indirectInstructions = this.instructionService.lambdaQuery()
                .eq(BInstruction::getSatelliteId, satelliteId)
                .eq(BInstruction::getType, 2)
                .eq(BInstruction::getIsDisable, false)
                .list();
        return CommonResponse.success(indirectInstructions);
    }

    /**
     * 添加指令到系统
     */
    @RequestMapping(value = "/addInstruction")
    public CommonResponse<?> addInstruction(@RequestBody BInstruction instruction) {
        this.instructionService.save(instruction);
        return CommonResponse.success();
    }

    /**
     * 删除系统中指令
     */
    @RequestMapping(value = "/removeInstruction")
    public CommonResponse<?> removeInstruction(Long id) {
        this.instructionService.removeById(id);
        return CommonResponse.success();
    }

    /**
     * 禁用系统中指令
     */
    @RequestMapping(value = "/disableInstruction")
    public CommonResponse<?> disableInstruction(Long id) {
        this.instructionService.lambdaUpdate().eq(BInstruction::getId, id).set(BInstruction::getIsDisable, true).update();
        return CommonResponse.success();
    }

    @RequestMapping(value = "/lockSatelliteStatus")
    public CommonResponse<String> lockSatelliteStatus(@RequestParam("satId") Long satId) {
        //判断是否已经启动了线程
        String redisKey = String.format( RedisGlobalConstant.STRING_SMC_SATELLITE_UP_STATUS,satId);
        if(!redisService.hasKey(redisKey)){
            log.info("启动上行状态判断线程 #{}",satId);
            CachedThreadPoolSingleton.getInstance().execute(()->{
                redisService.set(redisKey,Boolean.FALSE.toString());
                BWatchRule comRule = watchRuleService.lambdaQuery().eq(BWatchRule::getType,WatchTypeEnum.PROGRAM_INS_BLOCK_COM_BEFORE).eq(BWatchRule::getSatelliteId,satId).last(SystemGlobalConstant.LAST_ONE).one();
                if(ObjectUtil.isNotEmpty(comRule)){
                    //循环填充上行状态
                    while (redisService.hasKey(redisKey)){
                        try{
                            CommonResponse<Boolean> validateRet =  healthMonitorFeignService.validateFormula(comRule.getFormula());
                            redisService.set(redisKey,String.valueOf(validateRet.getInfo()));
                        }catch (Exception e){
                            redisService.set(redisKey,Boolean.FALSE.toString());
                            log.error("表达式计算错误",e);
                        }
                        ThreadUtil.safeSleep(1000);
                    }
                }
                log.info("上行状态判断线程 #{} 运行结束",satId);
            });
        }
        return CommonResponse.success();
    }

    /**
     * 接收软件上注指令excel
     */
    @RequestMapping(value = "/handleUploadInstructionExcel")
    public CommonResponse<?> handleUploadInstructionExcel(@RequestParam MultipartFile file,
                                                          @RequestParam Long satelliteId,
                                                          @RequestParam String category,
                                                          HttpServletRequest request) {
        String tempName = UUID.randomUUID() + ".xlsx";
        String tempPath = System.getProperty("java.io.tmpdir") + File.separator + tempName;
        File excel = new File(tempPath);
        try {
            file.transferTo(excel);
            log.info("已接收到上注指令excel({})，准备将其移动到{}", file.getOriginalFilename(), tempPath);
        } catch (IOException e) {
            log.error("上注指令excel移动失败！", e);
        }

        /* 解析Excel */
        ExcelReader excelReader = ExcelUtil.getReader(tempPath);
        List<UploadInstruction> rawUploadInstructions = excelReader.readAll(UploadInstruction.class);
        List<UploadInstruction> uploadInstructions = new ArrayList<>();

        BSatellite satellite = this.satelliteService.getById(satelliteId);
        String insSatCode = satellite.getInstructionSatelliteCode();
        String header = "0" + insSatCode;
        for (UploadInstruction ins : rawUploadInstructions) {
            String content = StrUtil.deleteWhitespace(ins.getContent()).toUpperCase();
            if (!ObjectUtils.allNotNull(ins.getCode(), ins.getName(), content, ins.getChannelCode())) {
                continue;
            }
            ins.setContent(content);
            if (content.startsWith(header)) {
                excelReader.close();
                excel.delete();
                return CommonResponse.error("上注指令excel中存在已封装好的指令:" + content);
            }
            uploadInstructions.add(ins);
        }
        int uploadInsListSize = uploadInstructions.size();
        if (uploadInsListSize == 0) {
            excelReader.close();
            excel.delete();
            return CommonResponse.error("上传的上注指令excel格式错误或内容为空！");
        }

        /* 入库b_instruction表 */
        List<BInstruction> instructions = new ArrayList<>();
        InstructionFactory instructionFactory = new InstructionFactory(satelliteId);
        uploadInstructions.forEach(uploadInstruction -> {
            String dataBlock = instructionFactory.generateDataBlock(uploadInstruction);
            instructions.add(BInstruction.builder()
                    .id(IdUtil.getSnowflake(0, 0).nextId())
                    .code(uploadInstruction.getCode())
                    .name(uploadInstruction.getName())
                    .type(InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK)
                    .content(dataBlock)
                    .isDisable(false)
                    .satelliteId(satelliteId)
                    .category(category)
                    .build());
        });
        this.instructionService.saveBatch(instructions);
        log.info("上注指令excel解析成功，正确数据条数：{}", uploadInsListSize);

        /* 入库r_telemetry_instruction表 */
        List<RTelemetryPlanInstruction> planInstructions = new ArrayList<>();
        LocalDateTime insertTime = LocalDateTime.now();
        Long userId = satBasicFeignService.getUserInfo(StpUtil.getToken(request)).getId();

        // 自动添加指令到头部
        RTelemetryPlanInstruction lastIns = this.telemetryPlanInstructionService.lambdaQuery()
                .select(RTelemetryPlanInstruction::getSort)
                .eq(RTelemetryPlanInstruction::getSatelliteId, satelliteId)
                .eq(RTelemetryPlanInstruction::getInstructionSendType, InsSendTypeEnum.UPLOAD_SEND.getType())
                .eq(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.HANDLE_WAITING.getStatus())
                .orderByDesc(RTelemetryPlanInstruction::getSort)
                .last("limit 1 offset 0")
                .one();
        int lastSort = 0;
        if (ObjectUtil.isNotEmpty(lastIns)) {
            lastSort = lastIns.getSort() + 1;
        } else {
            lastSort = telemetryPlanInstructionService.lambdaQuery()
                    .eq(RTelemetryPlanInstruction::getInstructionSendType, InsSendTypeEnum.UPLOAD_SEND.getType())
                    .eq(RTelemetryPlanInstruction::getSatelliteId, satelliteId)
                    .count();
        }
        AtomicInteger sortIndex = new AtomicInteger(lastSort);
        instructions.forEach(instruction -> {
            planInstructions.add(RTelemetryPlanInstruction.builder()
                    .instructionType(InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK)
                    .content(instruction.getContent())
                    .instructionId(instruction.getId())
                    .sort(sortIndex.getAndIncrement())
                    .description(instruction.getName())
                    .sendStatus(InstructionStatusEnum.HANDLE_WAITING)
                    .insertTime(insertTime)
                    .sendType(InsJudgeTypeEnum.AUTO.getInsertType())
                    .insertUserId(userId)
                    .instructionSendType(InsSendTypeEnum.UPLOAD_SEND)
                    .queueName(QueueTypeEnum.UPLOAD.getName())
                    .satelliteId(satelliteId)
                    .build());
        });
        this.telemetryPlanInstructionService.saveBatch(planInstructions);
        /* 处理完毕后删除文件 */
        excelReader.close();
        excel.delete();

        return CommonResponse.success();
    }

}