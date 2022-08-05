package com.ht.cloud.utils.czml.writers.path;

import java.awt.*;
import java.util.Date;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-06-09
 **/
public interface PathInfoProvider {
    Date getStartDate();

    boolean getShowProperty();

    double getWidthProperty();

    Color getColorProperty();

    double getResolutionProperty();

    int getOrbitalTimeMinutes();
}
