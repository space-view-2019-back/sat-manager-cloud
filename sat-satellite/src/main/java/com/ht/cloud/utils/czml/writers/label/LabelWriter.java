package com.ht.cloud.utils.czml.writers.label;

import cesiumlanguagewriter.LabelCesiumWriter;
import cesiumlanguagewriter.PacketCesiumWriter;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-06-09
 **/

public class LabelWriter {
    private LabelInfoProvider labelInfoProvider;

    public LabelWriter() {
    }

    public void writeLabel(PacketCesiumWriter packetCesiumWriter) {
        LabelCesiumWriter labelCesiumWriter = packetCesiumWriter.openLabelProperty();
        labelCesiumWriter.writeFontProperty(this.labelInfoProvider.getFontProperty());
        labelCesiumWriter.writeHorizontalOriginProperty(this.labelInfoProvider.getHorizontalOriginProperty());
        labelCesiumWriter.writeOutlineWidthProperty(this.labelInfoProvider.getOutlineWidthProperty());
        labelCesiumWriter.writeTextProperty(this.labelInfoProvider.getTextProperty());
        labelCesiumWriter.writeShowProperty(this.labelInfoProvider.getShowProperty());
        labelCesiumWriter.writePixelOffsetProperty(this.labelInfoProvider.getPixelOffsetXProperty(), this.labelInfoProvider.getPixelOffsetYProperty());
        labelCesiumWriter.close();
    }

    public void setLabelInfoProvider(LabelInfoProvider labelInfoProvider) {
        this.labelInfoProvider = labelInfoProvider;
    }
}
