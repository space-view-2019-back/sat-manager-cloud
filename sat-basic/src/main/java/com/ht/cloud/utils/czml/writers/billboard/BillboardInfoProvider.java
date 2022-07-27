package com.ht.cloud.utils.czml.writers.billboard;

import cesiumlanguagewriter.CesiumResource;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-06-09
 **/
public interface BillboardInfoProvider {
    String getImageReferenceString();

    CesiumResource getImageProperty();

    double getScaleProperty();

    boolean getShowProperty();
}
