package com.ht.cloud.utils.orekit;

import java.io.File;
import java.time.LocalDateTime;
import java.util.Locale;

import javax.annotation.PostConstruct;

import org.orekit.data.DataContext;
import org.orekit.data.DataProvidersManager;
import org.orekit.data.DirectoryCrawler;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;
import org.springframework.stereotype.Component;

import com.ht.cloud.constant.SatInfoGlobalConstant;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-11-17
 **/
@Component
public class OrekitUtil {

    @PostConstruct
    public void init() {
        configureOrekit();
    }

    /**
     * configure Orekit
     */
    public static void configureOrekit() {
        final File home = new File(SatInfoGlobalConstant.BASE_PATH);
        final File orekitData = new File(home, "orekit-data");
        if (!orekitData.exists()) {
            System.err.format(Locale.US, "Failed to find %s folder%n", orekitData.getAbsolutePath());
            System.err.format(Locale.US,
                "You need to download %s from %s, unzip it in %s and rename it 'orekit-data' for this tutorial to work%n",
                "orekit-data-master.zip",
                "https://gitlab.orekit.org/orekit/orekit-data/-/archive/master/orekit-data-master.zip",
                home.getAbsolutePath());
            System.exit(1);
        }
        final DataProvidersManager manager = DataContext.getDefault().getDataProvidersManager();
        manager.addProvider(new DirectoryCrawler(orekitData));
    }

    public static AbsoluteDate getAbsoluteDate(LocalDateTime localDateTime) {
        int year = localDateTime.getYear();
        int month = localDateTime.getMonthValue();
        int day = localDateTime.getDayOfMonth();
        int hour = localDateTime.getHour();
        int minute = localDateTime.getMinute();
        int second = localDateTime.getSecond();
        return new AbsoluteDate(year, month, day, hour, minute, second, TimeScalesFactory.getUTC());
    }

}
