package com.ht.cloud.utils.czml.writers.position;

import java.util.Date;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-06-09
 **/
public interface PositionInfoProvider {
    Date getStartDate();

    Date getEndDate();

    int getTimeStep();

    double getX(Date date);

    double getY(Date date);

    double getZ(Date date);
}
