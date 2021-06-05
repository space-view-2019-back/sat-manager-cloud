package com.ht.cloud.utils.orekit;

import java.io.File;
import java.net.URISyntaxException;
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

import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-11-17
 **/
@Component
@Slf4j
public class OrekitUtil {

    @PostConstruct
    public void init() {
        try {
			configureOrekit();
		} catch (Exception e) {
			log.error(e.getMessage(),e);
		}
    }

    /**
     * configure Orekit
     * @throws Exception 
     */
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

    public static AbsoluteDate getAbsoluteDate(LocalDateTime localDateTime) {
        int year = localDateTime.getYear();
        int month = localDateTime.getMonthValue();
        int day = localDateTime.getDayOfMonth();
        int hour = localDateTime.getHour();
        int minute = localDateTime.getMinute();
        int second = localDateTime.getSecond();
        return new AbsoluteDate(year, month, day, hour, minute, second, TimeScalesFactory.getUTC());
    }
    
    public static void main(String[] args) {
    	try {
			configureOrekit();
		} catch (Exception e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
	}
    

}
