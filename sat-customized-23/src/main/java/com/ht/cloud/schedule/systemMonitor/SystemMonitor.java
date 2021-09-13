package com.ht.cloud.schedule.systemMonitor;

import cn.hutool.core.date.DateUtil;
import com.alibaba.fastjson.JSON;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.schedule.systemMonitor.bo.*;
import com.ht.cloud.schedule.systemMonitor.util.ListenerDisk;
import com.ht.cloud.schedule.systemMonitor.util.ListenerNet;
import com.ht.cloud.schedule.systemMonitor.util.ListenerRaid;
import com.ht.cloud.schedule.systemMonitor.util.ListenerThreadNum;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GlobalMemory;
import oshi.hardware.HardwareAbstractionLayer;
import oshi.util.Util;

import javax.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: 系统状态上报接口
 * @author: JiachengLai
 * @create: 2021-07-20
 **/

@Slf4j
@Component
public class SystemMonitor {
    private LocalDateTime systemStartTime;

    @Autowired
    private IRedisService redisService;

    @PostConstruct
    public void postConstruct() {
        this.systemStartTime = LocalDateTime.now();
    }

    // @Scheduled(fixedRate = 10000)
    public void getSystemStatus() {
        String timeFormat = "yyyy-MM-dd HH:mm:ss";
        SystemStatus systemStatus = new SystemStatus();

        systemStatus.setSourceSys("MCS");
        systemStatus.setType("info");
        systemStatus.setCreateTime(DateUtil.format(LocalDateTime.now(), timeFormat));
        systemStatus.setStartTime(DateUtil.format(this.systemStartTime, timeFormat));
        systemStatus.setPerformance(this.getPerformance());
        systemStatus.setProcessStatus(this.getProcessStatuses());

        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        MediaType type = MediaType.parseMediaType("application/json; charset=UTF-8");
        headers.setContentType(type);
        headers.add("Accept", MediaType.APPLICATION_JSON.toString());
        log.info("最终上报数据：{}", JSON.toJSONString(systemStatus));
        String result = restTemplate.postForObject("http://172.16.13.1:8083/monitor/receive-sysinfo", systemStatus, String.class);
        log.info("调用系统状态上报接口，返回值{}", result);
    }

    private Performance getPerformance() {
        Performance performance = new Performance();
        SystemInfo si = new SystemInfo();
        HardwareAbstractionLayer hal = si.getHardware();
        /* CPU占用率 */
        CentralProcessor processor = hal.getProcessor();
        long[] prevTicks = processor.getSystemCpuLoadTicks();
        Util.sleep(1000);
        long[] ticks = processor.getSystemCpuLoadTicks();
        long nice = ticks[CentralProcessor.TickType.NICE.getIndex()] - prevTicks[CentralProcessor.TickType.NICE.getIndex()];
        long irq = ticks[CentralProcessor.TickType.IRQ.getIndex()] - prevTicks[CentralProcessor.TickType.IRQ.getIndex()];
        long softirq = ticks[CentralProcessor.TickType.SOFTIRQ.getIndex()] - prevTicks[CentralProcessor.TickType.SOFTIRQ.getIndex()];
        long steal = ticks[CentralProcessor.TickType.STEAL.getIndex()] - prevTicks[CentralProcessor.TickType.STEAL.getIndex()];
        long cSys = ticks[CentralProcessor.TickType.SYSTEM.getIndex()] - prevTicks[CentralProcessor.TickType.SYSTEM.getIndex()];
        long user = ticks[CentralProcessor.TickType.USER.getIndex()] - prevTicks[CentralProcessor.TickType.USER.getIndex()];
        long iowait = ticks[CentralProcessor.TickType.IOWAIT.getIndex()] - prevTicks[CentralProcessor.TickType.IOWAIT.getIndex()];
        long idle = ticks[CentralProcessor.TickType.IDLE.getIndex()] - prevTicks[CentralProcessor.TickType.IDLE.getIndex()];
        long totalCpu = user + nice + cSys + idle + iowait + irq + softirq + steal;
        double cpuUsage = (user * 100.0) / totalCpu;
        performance.setCpuUsage(cpuUsage);
        log.info("当前CPU使用率：{}%", cpuUsage);

        /* 内存使用率 */
        GlobalMemory globalMemory = hal.getMemory();
        long total = globalMemory.getTotal();
        long available = globalMemory.getAvailable();
        double memUsage = ((total - available) * 100.0) / total;
        performance.setMemoryUsage(memUsage);
        log.info("当前内存使用率：{}%", memUsage);

        // /* 执行获取系统信息脚本 */
        // List<String> monitorRaidSh = new ArrayList<String>() {{
        //     add("/bin/sh");
        //     add("-c");
        //     add("/opt/MegaRAID/MegaCli/MegaCli64 -CfgDsply -aALL > ./raidinfo.txt");
        // }};
        // List<String> monitorSh = new ArrayList<String>() {{
        //     add("/bin/sh");
        //     add("-c");
        //     add("./monitor.sh");
        // }};
        // List<String> ThreadNumSh = new ArrayList<String>() {{
        //     add("/bin/sh");
        //     add("-c");
        //     add("sudo ps axu|wc -l > threadNum.txt");
        // }};
        //
        // try {
        //     CommandUtil.run(monitorRaidSh.toArray(new String[monitorRaidSh.size()]));
        //     log.info("执行monitor_raid.sh成功");
        // } catch (Exception e) {
        //     log.error("执行monitor_raid.sh失败,", e);
        // }
        // try {
        //     CommandUtil.run(monitorSh.toArray(new String[monitorSh.size()]));
        //     log.info("执行monitor.sh成功");
        // } catch (Exception e) {
        //     log.error("执行monitor.sh失败,", e);
        // }
        // try {
        //     CommandUtil.run(ThreadNumSh.toArray(new String[ThreadNumSh.size()]));
        //     log.info("执行线程数采集成功");
        // } catch (Exception e) {
        //     log.error("执行线程数采集失败,", e);
        // }
        // Util.sleep(1100);

        /* Raid监视数据 */
        List<RaidMonitorParam> raidMonitorParams = ListenerRaid.get();
        performance.setRaidMonitorParams(raidMonitorParams);
        log.info("RaidMonitorParams状况：{}", JSON.toJSONString(raidMonitorParams));

        /* Disk监视数据 */
        List<DiskMonitorParam> diskMonitorParams = ListenerDisk.get();
        performance.setDiskMonitorParams(diskMonitorParams);
        log.info("RaidMonitorParams状况：{}", JSON.toJSONString(diskMonitorParams));

        /* Net监视数据 */
        List<NetMonitorParam> netMonitorParams = ListenerNet.get();
        performance.setNetMonitorParams(netMonitorParams);
        log.info("NetMonitorParams状况：{}", JSON.toJSONString(netMonitorParams));

        /* threadNum监视数据 */
        Integer threadNum = ListenerThreadNum.get();
        performance.setThreadNum(threadNum);
        log.info("ThreadNum状况：{}", threadNum);

        log.info("最终上报performance->{}", JSON.toJSONString(performance));
        return performance;
    }

    private List<ProcessStatus> getProcessStatuses() {
        Long dataSize = redisService.lSize(RedisGlobalConstant.LIST_SMC_ERROR_LOGS);
        if (dataSize > 0) {
            List<Object> logsJson = redisService.lRange(RedisGlobalConstant.LIST_SMC_ERROR_LOGS, 0, dataSize - 1);
            List<ProcessStatus> processStatuses = logsJson.stream().map(e -> JacksonUtil.parseObject(e.toString(), ProcessStatus.class)).collect(Collectors.toList());
            redisService.ltrim(RedisGlobalConstant.LIST_SMC_ERROR_LOGS, dataSize);
            return processStatuses;
        }

        List<ProcessStatus> processStatuses = new ArrayList<>();
        ProcessStatus processStatus = new ProcessStatus();
        processStatus.setWorkFlow("数传解析服务");
        processStatus.setIsOk(true);
        processStatuses.add(processStatus);
        return processStatuses;
    }
}
