package com.ht.cloud.utils.czml.writers.label;

import cesiumlanguagewriter.CesiumHorizontalOrigin;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-06-09
 **/
public interface LabelInfoProvider {
    String getFontProperty();

    CesiumHorizontalOrigin getHorizontalOriginProperty();

    double getOutlineWidthProperty();

    String getTextProperty();

    boolean getShowProperty();

    double getPixelOffsetXProperty();

    double getPixelOffsetYProperty();
}
