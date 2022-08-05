package com.ht.cloud.utils.czml.writers.path;

import gov.sandia.phoenix.elements.tle.TLE;

import java.awt.*;
import java.util.Date;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-06-09
 **/

public class TlePathInfoProvider implements PathInfoProvider {
    private TLE tle;
    private Color colorProperty;
    private double resolutionProperty;
    private double widthProperty;
    private boolean showProperty;
    private Date startDate;

    public TlePathInfoProvider() {
    }

    public void setTle(TLE tle) {
        this.tle = tle;
    }

    @Override
    public int getOrbitalTimeMinutes() {
        return (int) Math.round(1440.0D / Double.parseDouble(this.tle.line2().substring(52, 63)));
    }

    @Override
    public Color getColorProperty() {
        return this.colorProperty;
    }

    public void setColorProperty(Color colorProperty) {
        this.colorProperty = colorProperty;
    }

    @Override
    public double getResolutionProperty() {
        return this.resolutionProperty;
    }

    public void setResolutionProperty(double resolutionProperty) {
        this.resolutionProperty = resolutionProperty;
    }

    @Override
    public double getWidthProperty() {
        return this.widthProperty;
    }

    public void setWidthProperty(double widthProperty) {
        this.widthProperty = widthProperty;
    }

    @Override
    public boolean getShowProperty() {
        return this.showProperty;
    }

    public void setShowProperty(boolean showProperty) {
        this.showProperty = showProperty;
    }

    @Override
    public Date getStartDate() {
        return this.startDate;
    }

    public void setStartDate(Date startDate) {
        this.startDate = startDate;
    }
}