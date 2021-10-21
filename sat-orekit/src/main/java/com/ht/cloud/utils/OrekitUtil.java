package com.ht.cloud.utils;

import lombok.extern.slf4j.Slf4j;
import org.orekit.data.DataContext;
import org.orekit.data.DataProvidersManager;
import org.orekit.data.DirectoryCrawler;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.io.File;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-11-17
 **/

@Slf4j
@Component
@Profile("!EnableOrekit")
public class OrekitUtil {
    /**
     * 初始化Orekit
     */
    @PostConstruct
    public static void configureOrekit() throws Exception {
        String dataFolderPath = new File(OrekitUtil.class.getResource("/").toURI()).getAbsolutePath();
        final File orekitData = new File(dataFolderPath + "/orekit-data");
        if (!orekitData.exists()) {
            System.err.format(Locale.US, "Failed to find %s folder%n", orekitData.getAbsolutePath());
            System.err.format(Locale.US, "You need to download %s from %s, unzip it in %s and rename it 'orekit-data' for this tutorial to work%n",
                    "orekit-data-master.zip", "https://gitlab.orekit.org/orekit/orekit-data/-/archive/master/orekit-data-master.zip",
                    orekitData.getAbsolutePath());
            System.exit(1);
        }
        final DataProvidersManager manager = DataContext.getDefault().getDataProvidersManager();
        manager.addProvider(new DirectoryCrawler(orekitData));
    }

    /**
     * LocalDateTime转AbsoluteDate
     */
    public static AbsoluteDate getAbsoluteDate(LocalDateTime localDateTime) {
        int year = localDateTime.getYear();
        int month = localDateTime.getMonthValue();
        int day = localDateTime.getDayOfMonth();
        int hour = localDateTime.getHour();
        int minute = localDateTime.getMinute();
        int second = localDateTime.getSecond();
        return new AbsoluteDate(year, month, day, hour, minute, second, TimeScalesFactory.getUTC());
    }

    /**
     * AbsoluteDate转LocalDateTime
     */
    public static LocalDateTime toLocalDateTime(AbsoluteDate absoluteDate) {
        String time = absoluteDate.toString().replaceAll("T", " ");
        return DateUtil.toLocalDateTime(time, "yyyy-MM-dd HH:mm:ss.SSS");
    }

    public static void main(String[] args) {
        try {
            OrekitUtil.configureOrekit();
        } catch (Exception e) {
            e.printStackTrace();
        }
        AbsoluteDate absoluteDate = OrekitUtil.getAbsoluteDate(LocalDateTime.now());
        LocalDateTime localDateTime = toLocalDateTime(absoluteDate);
    }
}
