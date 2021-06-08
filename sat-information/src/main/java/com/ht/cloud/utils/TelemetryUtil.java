package com.ht.cloud.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;

public class TelemetryUtil {
	
	 /**
     * 从航天驭星推过来的TCP包中获取遥测帧
     */
    public static List<String> getFrameListByTcpData(String regex, String tcpData) {
        Matcher matcher = RegexUtil.getMatcherByRegAndData(regex, StrUtil.deleteWhitespace(tcpData.toUpperCase()));
        List<String> telemetryFrameList = new ArrayList<>();
        while (matcher.find()) {
            telemetryFrameList.add(matcher.group());
        }
        return telemetryFrameList;
    }

}
