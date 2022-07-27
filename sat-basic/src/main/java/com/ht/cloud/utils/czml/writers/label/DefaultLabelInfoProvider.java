package com.ht.cloud.utils.czml.writers.label;

import cesiumlanguagewriter.CesiumHorizontalOrigin;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-06-09
 **/

public class DefaultLabelInfoProvider implements LabelInfoProvider {
    private String fontProperty = "11pt Lucida Console";
    private CesiumHorizontalOrigin horizontalOriginProperty;
    private double outlineWidthProperty;
    private String textProperty;
    private boolean showProperty;
    private double pixelOffsetXProperty;
    private double pixelOffsetYProperty;

    public DefaultLabelInfoProvider() {
        this.horizontalOriginProperty = CesiumHorizontalOrigin.LEFT;
        this.outlineWidthProperty = 2.0D;
        this.textProperty = "Satellite";
        this.showProperty = true;
        this.pixelOffsetXProperty = 15.0D;
        this.pixelOffsetYProperty = 0.0D;
    }

    public String getFontProperty() {
        return this.fontProperty;
    }

    public void setFontProperty(String fontProperty) {
        this.fontProperty = fontProperty;
    }

    public CesiumHorizontalOrigin getHorizontalOriginProperty() {
        return this.horizontalOriginProperty;
    }

    public void setHorizontalOriginProperty(CesiumHorizontalOrigin horizontalOriginProperty) {
        this.horizontalOriginProperty = horizontalOriginProperty;
    }

    public double getOutlineWidthProperty() {
        return this.outlineWidthProperty;
    }

    public void setOutlineWidthProperty(double outlineWidthProperty) {
        this.outlineWidthProperty = outlineWidthProperty;
    }

    public String getTextProperty() {
        return this.textProperty;
    }

    public void setTextProperty(String textProperty) {
        this.textProperty = textProperty;
    }

    public boolean getShowProperty() {
        return this.showProperty;
    }

    public void setShowProperty(boolean showProperty) {
        this.showProperty = showProperty;
    }

    public double getPixelOffsetXProperty() {
        return this.pixelOffsetXProperty;
    }

    public void setPixelOffsetXProperty(double pixelOffsetXProperty) {
        this.pixelOffsetXProperty = pixelOffsetXProperty;
    }

    public double getPixelOffsetYProperty() {
        return this.pixelOffsetYProperty;
    }

    public void setPixelOffsetYProperty(double pixelOffsetYProperty) {
        this.pixelOffsetYProperty = pixelOffsetYProperty;
    }
}
