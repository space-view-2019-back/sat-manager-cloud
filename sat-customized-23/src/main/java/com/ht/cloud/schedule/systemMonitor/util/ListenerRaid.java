package com.ht.cloud.schedule.systemMonitor.util;


import cn.hutool.core.io.FileUtil;
import com.ht.cloud.schedule.systemMonitor.bo.RaidMonitorParam;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.sql.Timestamp;
import java.util.*;
import java.util.regex.Matcher;

/**
 * @ClassName ListenerMemory
 * @Description 监视维护系统-监控服务器硬盘各项状态 详情见监视维护分系统_实施方案v0.1（32页）
 * @Author cq
 * @Date 2020年12月11日15:00:43
 * @Version 1.0
 */
@Slf4j
public class ListenerRaid {
    public static List<RaidMonitorParam> get() {
        //本地
        String raidInfoPath = ServiceUtil.serviceUtil.customizedEnumerate23Service.getValue("SystemMonitorRaidInfoFilePath");
        ListenerRaid LR = new ListenerRaid();
        List<RaidMonitorParam> result = LR.listenerRaid(raidInfoPath, "123", "GK01");

        String raidRateInfoPath = ServiceUtil.serviceUtil.customizedEnumerate23Service.getValue("SystemMonitorRaidRateInfoFilePath");
        String rateInfo = FileUtil.readUtf8String(raidRateInfoPath);
        Matcher matcher = RegexUtil.getMatcher("sda\\s+(\\w+\\.+\\w+)\\s+(\\w+\\.+\\w+)\\s+(\\w+\\.+\\w+)\\s+(\\w+\\.+\\w+)\\s+(\\w+\\.+\\w+)\\s+(\\w+\\.+\\w+)\\s+(\\w+\\.+\\w+)\\s+(\\w+\\.+\\w+)\\s+(\\w+\\.+\\w+)\\s+(\\w+\\.+\\w+)\\s+(\\w+\\.+\\w+)\\s+(\\w+\\.+\\w+)\\s+(\\w+\\.+\\w+)\\s+",
                rateInfo);
        if (matcher.find()) {
            String readRate = matcher.group(5);
            String writeRate = matcher.group(6);
            result.get(0).setDiskioreadrate(Double.valueOf(readRate));
            result.get(0).setDiskiowriterate(Double.valueOf(writeRate));
        }
        return result;
    }

    public List<RaidMonitorParam> listenerRaid(String raidInfoPath, String logDeviceid, String hostname) {
        List<RaidMonitorParam> result = new ArrayList<>();
        List<Map<String, String>> list = getRaidMap(raidInfoPath);

        Boolean allState = true;
        for (Map<String, String> map : list) {
            RaidMonitorParam raidMonitorParam = new RaidMonitorParam();
            raidMonitorParam.setUuid(UUID.randomUUID().toString().replaceAll("-", ""));
            raidMonitorParam.setLogdeviceid(logDeviceid);
            raidMonitorParam.setHostname(hostname);
            raidMonitorParam.setCreateTime(new Timestamp(System.currentTimeMillis()));
            raidMonitorParam.setAdapter(Integer.valueOf(map.get("adapter")));
            raidMonitorParam.setProductName(map.get("productName"));
            raidMonitorParam.setDiskGroup(Integer.valueOf(map.get("diskGroup")));
            raidMonitorParam.setRaidLevel(map.get("raidLevel"));
            raidMonitorParam.setRaidState(map.get("raidState"));
            if (!"OPTIMAL".equalsIgnoreCase(raidMonitorParam.getRaidState())) {
                allState = false;
            }
            raidMonitorParam.setPhysicalDisk(Integer.valueOf(map.get("physicalDisk")));
            raidMonitorParam.setSlotNumber(Integer.valueOf(map.get("slotNumber")));
            raidMonitorParam.setWWN(map.get("WWN"));
            raidMonitorParam.setInquiryData(map.get("inquiryData").replaceAll(" +", " "));
            raidMonitorParam.setRawSize(Double.valueOf(map.get("rawSize")));
            raidMonitorParam.setDiskState(map.get("state"));
            raidMonitorParam.setFailureCount(Integer.valueOf(map.get("failureCount")));
            result.add(raidMonitorParam);
        }

        for (RaidMonitorParam rt : result) {
            rt.setAllState(allState);
        }
        return result;
    }

    public List<Map<String, String>> getRaidMap(String raidInfoPath) {
        FileReader fr = null;
        BufferedReader br = null;
        String[] lineArrs = null;

        List<Map<String, String>> list = new ArrayList<>();
        Map<String, String> raidMap = new HashMap<String, String>();
        try {
            fr = new FileReader(raidInfoPath);
            br = new BufferedReader(fr);
            String line = "";
            String adapter = "0";
            String diskGroup = "0";
            String productName = "";
            String raidLevel = "raid1";
            String raidState = "Optimal";
            while ((line = br.readLine()) != null) {
                //line = line.trim();
                lineArrs = line.split(":");
                if (lineArrs.length > 0 && !lineArrs[0].equals("")) {
                    String key = lineArrs[0].trim();
                    if (key.equals("Adapter")) {
                        adapter = lineArrs[1].trim();
                    }
                    if (key.equals("Product Name")) {
                        productName = lineArrs[1].trim();
                    }
                    if (key.equals("DISK GROUP")) {
                        diskGroup = lineArrs[1].trim();
                    }
                    if (key.equals("RAID Level")) {
                        raidLevel = getRaidLevel(lineArrs[1].trim());
                    }
					/*
					* raid状态：
						OPTIMAL：是指逻辑驱动器状态正常，不需要修复或者已经修复成功。
						DEGRADED：是指逻辑驱动器处于降级状态，这个时候驱动器还可以被正常访问，		但是由于有一个硬盘掉线，所以没有安全冗余。通常在DEGRADED状态下需要做REBUILD修复。
						OFFLINE:是指逻辑驱动器中有两个或两个以上的硬盘掉线，逻辑驱动器处于不可被访问的状态。如果一个RAID5中有两块硬盘掉线，理论上来说，这个RAID阵列彻底失效，数据全部丢失，无法恢复,如果想要自己尝试，此时有很小的几率可以修复。在physical drive 下将坏硬盘force online！做一块后重启看结果！
						READY：可用的，能够被卡识别，而且没有配置过的硬盘。可以把READY状态的硬盘配置在阵列中，或者配置为热备盘。
						Hot Spare（热备用）：当一个磁盘出现故障时，准备使用的加电待用磁盘；
						* */
                    if (key.equals("State")) {
                        raidState = lineArrs[1].trim();
                    }
                    if (key.equals("Physical Disk")) {
                        if (raidMap.size() > 0) {
                            list.add(raidMap);
                        }
                        raidMap = new HashMap<String, String>();
                        raidMap.put("adapter", adapter);
                        raidMap.put("productName", productName);
                        raidMap.put("diskGroup", diskGroup);
                        raidMap.put("raidLevel", raidLevel);
                        raidMap.put("raidState", raidState);
                        raidMap.put("physicalDisk", lineArrs[1].trim());
                    }
                    if (key.equals("Slot Number")) {
                        raidMap.put("slotNumber", lineArrs[1].trim());
                    }
                    if (key.equals("WWN")) {
                        raidMap.put("WWN", lineArrs[1].trim());
                    }
                    if (key.equals("Inquiry Data")) {
                        raidMap.put("inquiryData", lineArrs[1].trim());
                    }
                    if (key.equals("Raw Size")) {
                        raidMap.put("rawSize", lineArrs[1].trim().substring(0, lineArrs[1].trim().indexOf("B") - 2));
                    }
					/*
					* Firmware state	磁盘状态
						Firmware state: Online, Spun Up	磁盘正常
						Firmware state: Unconfigured(good), Spun Up	磁盘已安装，但未启用
						Firmware state: Unconfigured(bad)	故障， 对应hwcheck的 Non-Critical
						Firmware state: Failed	故障， 对应hwcheck的Critical
						Firmware state: Rebuild	重建，一般在更换磁盘时显示
						Enclosure Device ID: 32	设备*/
                    if (key.equals("Firmware state")) {
                        raidMap.put("state", lineArrs[1].trim());
                    }
                    if (key.equals("Predictive Failure Count")) {
                        raidMap.put("failureCount", lineArrs[1].trim());
                    }
                    if (key.equals("Exit Code")) {
                        list.add(raidMap);
                    }
                }

            }
        } catch (FileNotFoundException e) {
            log.info("raidInfo.txt文件不存在");
            e.printStackTrace();
        } catch (IOException e) {
            log.info("raidInfo.txt发生错误");
            e.printStackTrace();
        } finally {
            try {
                br.close();
                fr.close();
            } catch (IOException e) {
                log.info("raidInfo.txt被占用，无法关闭文件流");
                e.printStackTrace();
            }
        }
        return list;
    }


    public String getRaidLevel(String levelStr) {

        if (levelStr.trim().equals("Primary-1, Secondary-0, RAID Level Qualifier-0")) {
            return "raid1";
        }
        if (levelStr.trim().equals("Primary-0, Secondary-0, RAID Level Qualifier-0")) {
            return "rai01";
        }
        if (levelStr.trim().equals("Primary-5, Secondary-0, RAID Level Qualifier-3")) {
            return "raid5";
        }
        if (levelStr.trim().equals("Primary-1, Secondary-0, RAID Leve2 Qualifier-0")) {
            return "raid10";
        }

        return "raid1";
    }
}
