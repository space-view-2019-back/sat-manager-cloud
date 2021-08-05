package com.ht.cloud.schedule.systemMonitor.util;

import com.ht.cloud.schedule.systemMonitor.bo.DiskMonitorParam;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.*;

/**
 * @ClassName ListenerMemory
 * @Description 监视维护系统-监控服务器硬盘各项状态 详情见监视维护分系统_实施方案v0.1（32页）
 * @Author cq
 * @Date 2020年12月11日15:00:43
 * @Version 1.0
 */
@Slf4j
public class ListenerDisk {

    public static List<DiskMonitorParam> get() {
        //本地
        String diskPath = ServiceUtil.serviceUtil.customizedEnumerate23Service.getValue("SystemMonitorDiskFilePath");
        ListenerDisk LD = new ListenerDisk();
        List<DiskMonitorParam> list = LD.listenerDisk(diskPath, "123456", "GK01");
        System.out.println(list.toString());
        return list;
    }

    public List<DiskMonitorParam> listenerDisk(String diskPath, String logDeviceid, String hostname) {
        List<DiskMonitorParam> diskMonitorParamList = new ArrayList<>();
        List<Map<String, String>> diskList = getDiskMap(diskPath);
        if (diskList.size() > 0) {
            for (Map<String, String> diskMap : diskList) {

                long block_size = Long.parseLong(diskMap.get("f_bsize")); /*获取一个block的大小*/
                //获取使用容量
                Long used_size = (Long.parseLong(diskMap.get("f_blocks")) - Long.parseLong(diskMap.get("f_bavail"))) * block_size;
                //获取普通用户和超级用户的磁盘剩余存储空间。
                Long bfree = Long.parseLong(diskMap.get("f_bfree")) * block_size;
                //获取普通用户的磁盘剩余存储空间。。
                Long bavail = Long.parseLong(diskMap.get("f_bavail")) * block_size;
                //获取总容量
                Long total_size = Long.parseLong(diskMap.get("f_blocks")) * block_size;
                //获取使用率
                double utilization = ((double) used_size / (double) total_size) * 100;
                BigDecimal b = new BigDecimal(utilization);
                utilization = b.setScale(1, BigDecimal.ROUND_HALF_UP).doubleValue();

                //获取总节点数。
                long tatal_inodes = Long.parseLong(diskMap.get("f_files"));
                //获取已使用节点数。
                long used_inodes = tatal_inodes - Long.parseLong(diskMap.get("f_favail"));
                //获取inode 使用率
                double utilization_inodes = ((double) used_inodes / (double) tatal_inodes) * 100;
                b = new BigDecimal(utilization_inodes);
                utilization_inodes = b.setScale(1, BigDecimal.ROUND_HALF_UP).doubleValue();

                //获取硬盘名称
                String diskname = diskMap.get("f_diskname");

                DiskMonitorParam diskMonitorParam = new DiskMonitorParam();
                diskMonitorParam.setUsed_disk(used_size);
                diskMonitorParam.setFree_disk(bfree);
                diskMonitorParam.setAvail_disk(bavail);
                diskMonitorParam.setTotal_disk(total_size);
                diskMonitorParam.setUtilization_disk(utilization);
                diskMonitorParam.setInode_disk(utilization_inodes);
                diskMonitorParam.setDiskname(diskname);
                diskMonitorParam.setUuid(UUID.randomUUID().toString().replaceAll("-", ""));
                diskMonitorParam.setBadchannel(0);
                diskMonitorParam.setHostname(hostname);
                diskMonitorParam.setLogdeviceid(logDeviceid);
                diskMonitorParam.setCreateTime(new Timestamp(System.currentTimeMillis()));
                diskMonitorParamList.add(diskMonitorParam);
            }
        }

        /*List<Map<String, String>> diskIOList = getDiskIOMap(diskIOPath);
        if (diskIOList.size() <= 0) {
            try {
                Thread.sleep(1000);
                diskIOList = getDiskIOMap(diskIOPath);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
        if (diskIOList.size() > 0) {
            for (Map<String, String> map : diskIOList) {
                double readiops = Double.parseDouble(map.get("readiops"));
                double writeiops = Double.parseDouble(map.get("writeiops"));
                double readbytes = Double.parseDouble(map.get("readbytes")) * 1024;
                double writebytes = Double.parseDouble(map.get("writebytes")) * 1024;

                readbytes = getParam_Num(readbytes);
                writebytes = getParam_Num(writebytes);
                readiops = getParam_Num(readiops);
                writeiops = getParam_Num(writeiops);

                for (DiskMonitorParam diskMonitorParam : diskMonitorParamList) {
                    if (map.get("diskname").equals(diskMonitorParam.getDiskname())) {
                        diskMonitorParam.setReadbytes(readbytes);
                        diskMonitorParam.setWritebytes(writebytes);
                        diskMonitorParam.setReadiops(readiops);
                        diskMonitorParam.setWriteiops(writeiops);
                    }
                }
            }

        }*/
        return diskMonitorParamList;
    }

    public List<DiskMonitorParam> listenerDiskForNew(String diskPath, String logDeviceid, String hostname) {
        List<DiskMonitorParam> diskMonitorParamList = new ArrayList<>();
        List<Map<String, String>> diskList = getDiskMap(diskPath);
        if (diskList.size() > 0) {
            for (Map<String, String> diskMap : diskList) {

                long block_size = Long.parseLong(diskMap.get("f_bsize")); /*获取一个block的大小*/
                //获取使用容量
                Long used_size = (Long.parseLong(diskMap.get("f_blocks")) - Long.parseLong(diskMap.get("f_bavail"))) * block_size * 1024;
                //获取普通用户和超级用户的磁盘剩余存储空间。
                Long bfree = Long.parseLong(diskMap.get("f_bfree")) * block_size * 1024;
                //获取普通用户的磁盘剩余存储空间。。
                Long bavail = Long.parseLong(diskMap.get("f_bavail")) * block_size * 1024;
                //获取总容量
                Long total_size = Long.parseLong(diskMap.get("f_blocks")) * block_size * 1024;
                //获取使用率
                double utilization = ((double) used_size / (double) total_size) * 100;
                BigDecimal b = new BigDecimal(utilization);
                utilization = b.setScale(1, BigDecimal.ROUND_HALF_UP).doubleValue();

                //获取总节点数。
                long tatal_inodes = Long.parseLong(diskMap.get("f_files")) * 1024;
                //获取已使用节点数。
                long used_inodes = tatal_inodes - Long.parseLong(diskMap.get("f_favail")) * 1024;
                //获取inode 使用率
                double utilization_inodes = ((double) used_inodes / (double) tatal_inodes) * 100;
                b = new BigDecimal(utilization_inodes);
                utilization_inodes = b.setScale(1, BigDecimal.ROUND_HALF_UP).doubleValue();

                //获取硬盘名称
                String diskname = diskMap.get("f_diskname");

                DiskMonitorParam diskMonitorParam = new DiskMonitorParam();
                diskMonitorParam.setUsed_disk(used_size);
                diskMonitorParam.setFree_disk(bfree);
                diskMonitorParam.setAvail_disk(bavail);
                diskMonitorParam.setTotal_disk(total_size);
                diskMonitorParam.setUtilization_disk(utilization);
                diskMonitorParam.setInode_disk(utilization_inodes);
                diskMonitorParam.setDiskname(diskname);
                diskMonitorParam.setUuid(UUID.randomUUID().toString().replaceAll("-", ""));
                diskMonitorParam.setBadchannel(0);
                diskMonitorParam.setHostname(hostname);
                diskMonitorParam.setLogdeviceid(logDeviceid);
                diskMonitorParam.setCreateTime(new Timestamp(System.currentTimeMillis()));
                diskMonitorParamList.add(diskMonitorParam);
            }
        }
        return diskMonitorParamList;
    }

    public List<Map<String, String>> getDiskMap(String diskPath) {
        FileReader fr = null;
        BufferedReader br = null;
        String[] lineArrs;

        List<Map<String, String>> list = new ArrayList<>();
        Map<String, String> diskMap = new HashMap<>();
        try {
            fr = new FileReader(diskPath);
            br = new BufferedReader(fr);
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.contains("error")) {
                    System.out.println("读取硬盘数据有错误：statvfs为空");
                }
                lineArrs = line.split("\\s+");
                if (lineArrs.length > 0 && !lineArrs[0].equals("")) {
                    if (line.contains("end")) {
                        list.add(diskMap);
                        diskMap = new HashMap<>();
                    } else if (lineArrs.length > 1) {
                        String param = lineArrs[0];
                        String valueStr = lineArrs[1];
                        diskMap.put(param, valueStr);
                    } else {
                        System.out.println("disk.txt文件格式有错误");
                    }
                }

            }
        } catch (FileNotFoundException e) {
            System.out.println("disk.txt文件不存在");
            e.printStackTrace();
        } catch (IOException e) {
            System.out.println("读取disk.txt发生错误");
            e.printStackTrace();
        } finally {
            try {
                br.close();
                fr.close();
            } catch (IOException e) {
                System.out.println("disk.txt被占用，无法关闭文件流");
                e.printStackTrace();
            }
        }
        return list;
    }

    /*Device:         rrqm/s   wrqm/s     r/s     w/s    rkB/s    wkB/s avgrq-sz avgqu-sz   await r_await w_await  svctm  %util
      vdb               0.00     0.00    0.00    2.00     0.00     4.00     4.00     0.00    0.50    0.00    0.50   0.50   0.10*/
    public List<Map<String, String>> getDiskIOMap(String diskIOPath) {
        boolean flag = false;
        FileReader fr = null;
        BufferedReader br = null;
        String[] lineArrs;
        Map<String, String> diskIOMap = new HashMap<>();
        List<Map<String, String>> list = new ArrayList<>();
        try {
            fr = new FileReader(diskIOPath);
            br = new BufferedReader(fr);
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                lineArrs = line.split("\\s+");
                if (flag && lineArrs.length > 6) {
                    String readiops = lineArrs[3];
                    String writeiops = lineArrs[4];
                    String readbytes = lineArrs[5];
                    String writebytes = lineArrs[6];
                    String diskname = lineArrs[0];

                    diskIOMap.put("readiops", readiops);
                    diskIOMap.put("writeiops", writeiops);
                    diskIOMap.put("readbytes", readbytes);
                    diskIOMap.put("writebytes", writebytes);
                    diskIOMap.put("diskname", diskname);

                    list.add(diskIOMap);
                    diskIOMap = new HashMap<>();
                }
                if (lineArrs[0].contains("Device")) {
                    flag = true;
                }
            }
        } catch (FileNotFoundException e) {
            System.out.println("disk.txt文件不存在");
            e.printStackTrace();
        } catch (IOException e) {
            System.out.println("读取disk.txt发生错误");
            e.printStackTrace();
        } finally {
            try {
                br.close();
                fr.close();
            } catch (IOException e) {
                System.out.println("disk.txt被占用，无法关闭文件流");
                e.printStackTrace();
            }
        }
        return list;
    }

    public double getParam_Num(Double params) {
        BigDecimal b = new BigDecimal(params);
        params = b.setScale(1, BigDecimal.ROUND_HALF_UP).doubleValue();
        return params;
    }
}
