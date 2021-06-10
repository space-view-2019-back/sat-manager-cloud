package com.ht.cloud.utils.czml.writers.packet;

import java.util.Date;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-06-09
 **/
public interface PacketInfoProvider {
    String getWriteId();

    String getWriteVersion();

    String getWriteDescriptionProperty();

    Date getStartAvailability();

    Date getEndAvailability();
}
