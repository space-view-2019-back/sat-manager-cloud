package com.ht.cloud.utils.czml.writers.billboard;

import cesiumlanguagewriter.BillboardCesiumWriter;
import cesiumlanguagewriter.PacketCesiumWriter;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-06-09
 **/

public class BillboardWriter {
    private BillboardInfoProvider billboardInfoProvider;

    public BillboardWriter() {
    }

    public void writeBillboard(PacketCesiumWriter packetCesiumWriter) {
        BillboardCesiumWriter billboardCesiumWriter = packetCesiumWriter.openBillboardProperty();
        billboardCesiumWriter.writeScaleProperty(this.billboardInfoProvider.getScaleProperty());
        if (this.billboardInfoProvider.getImageReferenceString() != null && !this.billboardInfoProvider.getImageReferenceString().isEmpty()) {
            billboardCesiumWriter.writeImagePropertyReference(this.billboardInfoProvider.getImageReferenceString());
        } else {
            billboardCesiumWriter.writeImageProperty(this.billboardInfoProvider.getImageProperty());
        }

        billboardCesiumWriter.writeShowProperty(this.billboardInfoProvider.getShowProperty());
        billboardCesiumWriter.close();
    }

    public void setBillboardInfoProvider(BillboardInfoProvider billboardInfoProvider) {
        this.billboardInfoProvider = billboardInfoProvider;
    }
}
