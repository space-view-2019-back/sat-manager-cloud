package com.ht.cloud.utils.czml.writers.billboard;

import cesiumlanguagewriter.CesiumImageFormat;
import cesiumlanguagewriter.CesiumResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-06-09
 **/

public class DefaultBillboardInfoProvider implements BillboardInfoProvider {
    private CesiumResource imageProperty;
    private String imageReferenceString;
    private boolean showProperty;
    private double scaleProperty;

    public DefaultBillboardInfoProvider() {
        try {
            ClassLoader classLoader = this.getClass().getClassLoader();
            PathMatchingResourcePatternResolver pathMatchingResourcePatternResolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = pathMatchingResourcePatternResolver.getResources("classpath:images/satellite.png");
            this.imageProperty = CesiumResource.fromStream(resources[0].getInputStream(), CesiumImageFormat.PNG);
        } catch (Exception var4) {
            var4.printStackTrace();
        }

        this.showProperty = true;
        this.scaleProperty = 0.15D;
    }

    @Override
    public String getImageReferenceString() {
        return this.imageReferenceString;
    }

    public void setImageReferenceString(String imageReferenceString) {
        this.imageReferenceString = imageReferenceString;
    }

    @Override
    public boolean getShowProperty() {
        return this.showProperty;
    }

    public void setShowProperty(boolean showProperty) {
        this.showProperty = showProperty;
    }

    @Override
    public double getScaleProperty() {
        return this.scaleProperty;
    }

    public void setScaleProperty(double scaleProperty) {
        this.scaleProperty = scaleProperty;
    }

    @Override
    public CesiumResource getImageProperty() {
        return this.imageProperty;
    }

    public void setImageProperty(CesiumResource imageProperty) {
        this.imageProperty = imageProperty;
    }
}
