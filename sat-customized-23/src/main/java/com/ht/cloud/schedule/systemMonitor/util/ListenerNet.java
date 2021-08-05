package com.ht.cloud.schedule.systemMonitor.util;

import com.ht.cloud.schedule.systemMonitor.bo.NetMonitorParam;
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
 * @ClassName ListenerNet
 * @Description 监控服务器网络各项状态 详情见监视维护分系统_实施方案v0.1（32页）
 * @Author cq
 * @Date 2020年12月11日15:00:05
 * @Version 1.0
 */
@Slf4j
public class ListenerNet {

    public static List<NetMonitorParam> get() {
        String path1 = ServiceUtil.serviceUtil.customizedEnumerate23Service.getValue("SystemMonitorNet1FilePath");
        String path2 = ServiceUtil.serviceUtil.customizedEnumerate23Service.getValue("SystemMonitorNet2FilePath");
        ListenerNet LN = new ListenerNet();
        List<NetMonitorParam> list = LN.listenerNet(path1, path2, 1, "123", "GK01");
        return list;
    }

    public List<NetMonitorParam> listenerNet(String path1, String path2, int second, String deviceUid, String hostName) {

        List<NetMonitorParam> netList = new ArrayList<>();
        List<Map<String, Object>> netMapList1 = getNetMap(path1, hostName);
        List<Map<String, Object>> netMapList2 = getNetMap(path2, hostName);

        if (netMapList1 != null && netMapList1.size() > 0 && netMapList2 != null && netMapList2.size() > 0) {
            Map<String, Object> netMap1 = netMapList1.get(0);
            Map<String, Object> netMap2 = netMapList2.get(0);
            Long in_bytes = ((Long) netMap2.get("in_bytes") - (Long) netMap1.get("in_bytes")) * 8;
            if (in_bytes < 0) {
                try {
                    Thread.currentThread().sleep(3000);
                    netMapList1 = getNetMap(path1, hostName);
                    netMapList2 = getNetMap(path2, hostName);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
            }
        }
        for (int i = 0; i < netMapList1.size(); i++) {
            Map<String, Object> netMap1 = netMapList1.get(i);
            Map<String, Object> netMap2 = netMapList2.get(i);
            String netWorkName = (String) netMap1.get("networkname");

            Long in_bytes = ((Long) netMap2.get("in_bytes") - (Long) netMap1.get("in_bytes")) * 8;
            Long out_bytes = ((Long) netMap2.get("out_bytes") - (Long) netMap1.get("out_bytes")) * 8;
            Long in_packages = (Long) netMap2.get("in_packets") - (Long) netMap1.get("in_packets");
            Long out_packages = (Long) netMap2.get("out_packets") - (Long) netMap1.get("out_packets");
            Long in_errorpackages = (Long) netMap2.get("in_errs") - (Long) netMap1.get("in_errs");
            Long out_errorpackages = (Long) netMap2.get("out_errs") - (Long) netMap1.get("out_errs");
            Long in_drops = (Long) netMap2.get("in_drop") - (Long) netMap1.get("in_drop");
            Long out_drops = (Long) netMap2.get("out_drop") - (Long) netMap1.get("out_drop");

            double in_bytes_per = getNetParam_PerSec(in_bytes, second);
            double out_bytes_per = getNetParam_PerSec(out_bytes, second);
            double in_packages_per = getNetParam_PerSec(in_packages, second);
            double out_packages_per = getNetParam_PerSec(out_packages, second);
            double in_errorpackages_per = getNetParam_PerSec(in_errorpackages, second);
            double out_errorpackages_per = getNetParam_PerSec(out_errorpackages, second);
            double in_drops_per = getNetParam_PerSec(in_drops, second);
            double out_drops_per = getNetParam_PerSec(out_drops, second);

            NetMonitorParam netMonitorParam = new NetMonitorParam();
            netMonitorParam.setUuid(UUID.randomUUID().toString().replaceAll("-", ""));
            netMonitorParam.setHostname(hostName);
            netMonitorParam.setNetworkname(netWorkName);
            netMonitorParam.setLogdeviceid(deviceUid);
            netMonitorParam.setCreateTime(new Timestamp(System.currentTimeMillis()));
            netMonitorParam.setDownstreamRate(in_bytes_per);
            netMonitorParam.setUpstreamRate(out_bytes_per);
            netMonitorParam.setIn_packages_per(in_packages_per);
            netMonitorParam.setOut_packages_per(out_packages_per);
            netMonitorParam.setIn_errorpackages_per(in_errorpackages_per);
            netMonitorParam.setOut_errorpackages_per(out_errorpackages_per);
            netMonitorParam.setIn_drops_per(in_drops_per);
            netMonitorParam.setOut_drops_per(out_drops_per);

            netList.add(netMonitorParam);
        }
        return netList;
    }

    /*Inter-|   Receive                                                |  Transmit
     face |bytes    packets errs drop fifo frame compressed multicast|bytes    packets errs drop fifo colls carrier compressed
      eth0: 4644123987 16898928    0    0    0     0          0         0 3855517752 15072000    0    0    0     0       0          0
        lo: 3724535811 15931221    0    0    0     0          0         0 3724535811 15931221    0    0    0     0       0          0
    */
    public static List<Map<String, Object>> getNetMap(String netPath, String hostname) {
        FileReader fr = null;
        BufferedReader br = null;
        String[] lineArrs = null;
        long[] stornetArrs = new long[8];
        long[] appnetArrs = new long[8];
        long[] enonetArrs = new long[8];
        List<Map<String, Object>> list = new ArrayList<>();
        try {
            fr = new FileReader(netPath);
            br = new BufferedReader(fr);
            String line = "";
            while ((line = br.readLine()) != null) {
                line = line.trim();
                lineArrs = line.split("\\s+");
                if ("GK01".equals(hostname)) {
                    if (lineArrs[0].contains("lo")) {
                        enonetArrs[0] += Long.valueOf(lineArrs[1]);
                        enonetArrs[1] += Long.valueOf(lineArrs[2]);
                        enonetArrs[2] += Long.valueOf(lineArrs[3]);
                        enonetArrs[3] += Long.valueOf(lineArrs[4]);
                        enonetArrs[4] += Long.valueOf(lineArrs[9]);
                        enonetArrs[5] += Long.valueOf(lineArrs[10]);
                        enonetArrs[6] += Long.valueOf(lineArrs[11]);
                        enonetArrs[7] += Long.valueOf(lineArrs[12]);
                    }
                    if (lineArrs[0].contains("em1")) {
                        stornetArrs[0] += Long.valueOf(lineArrs[1]);
                        stornetArrs[1] += Long.valueOf(lineArrs[2]);
                        stornetArrs[2] += Long.valueOf(lineArrs[3]);
                        stornetArrs[3] += Long.valueOf(lineArrs[4]);
                        stornetArrs[4] += Long.valueOf(lineArrs[9]);
                        stornetArrs[5] += Long.valueOf(lineArrs[10]);
                        stornetArrs[6] += Long.valueOf(lineArrs[11]);
                        stornetArrs[7] += Long.valueOf(lineArrs[12]);
                    }
                    if (lineArrs[0].contains("em2")) {
                        appnetArrs[0] += Long.valueOf(lineArrs[1]);
                        appnetArrs[1] += Long.valueOf(lineArrs[2]);
                        appnetArrs[2] += Long.valueOf(lineArrs[3]);
                        appnetArrs[3] += Long.valueOf(lineArrs[4]);
                        appnetArrs[4] += Long.valueOf(lineArrs[9]);
                        appnetArrs[5] += Long.valueOf(lineArrs[10]);
                        appnetArrs[6] += Long.valueOf(lineArrs[11]);
                        appnetArrs[7] += Long.valueOf(lineArrs[12]);
                    }
                } else {
                    if (lineArrs[0].contains("app-net") || lineArrs[0].contains("stor-net") || lineArrs[0].contains("eth0")) {
                        Map<String, Object> netMap = new HashMap<String, Object>();
                        netMap.put("networkname", lineArrs[0].replace(":", ""));
                        netMap.put("in_bytes", Long.valueOf(lineArrs[1]));
                        netMap.put("in_packets", Long.valueOf(lineArrs[2]));
                        netMap.put("in_errs", Long.valueOf(lineArrs[3]));
                        netMap.put("in_drop", Long.valueOf(lineArrs[4]));
                        netMap.put("out_bytes", Long.valueOf(lineArrs[9]));
                        netMap.put("out_packets", Long.valueOf(lineArrs[10]));
                        netMap.put("out_errs", Long.valueOf(lineArrs[11]));
                        netMap.put("out_drop", Long.valueOf(lineArrs[12]));
                        list.add(netMap);
                    }
                }
            }

            if ("GK01".equals(hostname)) {
                Map<String, Object> stornetMap = new HashMap<String, Object>();
                stornetMap.put("networkname", "em1");
                stornetMap.put("in_bytes", stornetArrs[0]);
                stornetMap.put("in_packets", stornetArrs[1]);
                stornetMap.put("in_errs", stornetArrs[2]);
                stornetMap.put("in_drop", stornetArrs[3]);
                stornetMap.put("out_bytes", stornetArrs[4]);
                stornetMap.put("out_packets", stornetArrs[5]);
                stornetMap.put("out_errs", stornetArrs[6]);
                stornetMap.put("out_drop", stornetArrs[7]);
                list.add(stornetMap);
                Map<String, Object> appnetMap = new HashMap<String, Object>();
                appnetMap.put("networkname", "em2");
                appnetMap.put("in_bytes", appnetArrs[0]);
                appnetMap.put("in_packets", appnetArrs[1]);
                appnetMap.put("in_errs", appnetArrs[2]);
                appnetMap.put("in_drop", appnetArrs[3]);
                appnetMap.put("out_bytes", appnetArrs[4]);
                appnetMap.put("out_packets", appnetArrs[5]);
                appnetMap.put("out_errs", appnetArrs[6]);
                appnetMap.put("out_drop", appnetArrs[7]);
                list.add(appnetMap);
                Map<String, Object> enonetMap = new HashMap<String, Object>();
                enonetMap.put("networkname", "lo");
                enonetMap.put("in_bytes", enonetArrs[0]);
                enonetMap.put("in_packets", enonetArrs[1]);
                enonetMap.put("in_errs", enonetArrs[2]);
                enonetMap.put("in_drop", enonetArrs[3]);
                enonetMap.put("out_bytes", enonetArrs[4]);
                enonetMap.put("out_packets", enonetArrs[5]);
                enonetMap.put("out_errs", enonetArrs[6]);
                enonetMap.put("out_drop", enonetArrs[7]);
                list.add(enonetMap);
            }
        } catch (FileNotFoundException e) {
            log.info("net.txt文件不存在");
            e.printStackTrace();
        } catch (IOException e) {
            log.info("读取net.txt发生错误");
            e.printStackTrace();
        } finally {
            try {
                br.close();
                fr.close();
            } catch (IOException e) {
                log.info("net.txt被占用，无法关闭文件流");
                e.printStackTrace();
            }
        }
        return list;
    }

    public static double getNetParam_PerSec(Long params, int second) {
        if (second == 0) {
            log.error("秒数为零，无法计算");
            return 0.0;
        }
        double result = params / second;
        BigDecimal b = new BigDecimal(result);
        result = b.setScale(1, BigDecimal.ROUND_HALF_UP).doubleValue();
        return result;
    }

    public HashMap getPingResult(String pingPath) {
        FileReader fr = null;
        BufferedReader br = null;
        String[] lineArrs = null;
        List<Map<String, Object>> list = new ArrayList<>();
        HashMap map = new HashMap();
        try {
            fr = new FileReader(pingPath);
            br = new BufferedReader(fr);
            String line = "";
            String nodeName = "";
            boolean result = true;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                lineArrs = line.split("\\s+");
                if (line.contains(("statistics"))) {
                    nodeName = lineArrs[1];
                }
                if (line.contains("received")) {
                    if (Integer.valueOf(lineArrs[3]) > 0) {
                        result = true;
                    } else {
                        result = false;
                    }
                    map.put(nodeName, result);
                }
            }
        } catch (FileNotFoundException e) {
            System.out.println("net.txt文件不存在");
            e.printStackTrace();
        } catch (IOException e) {
            System.out.println("读取net.txt发生错误");
            e.printStackTrace();
        } finally {
            try {
                br.close();
                fr.close();
            } catch (IOException e) {
                System.out.println("net.txt被占用，无法关闭文件流");
                e.printStackTrace();
            }
        }
        return map;
    }

    public static void main(String[] args) {
        List<NetMonitorParam> netMonitorParams = ListenerNet.get();
        System.out.println(netMonitorParams);
    }
}
