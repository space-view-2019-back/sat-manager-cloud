package com.ht.cloud.utils.czml.writers.packet;

import cesiumlanguagewriter.CesiumOutputStream;
import cesiumlanguagewriter.CesiumStreamWriter;
import cesiumlanguagewriter.PacketCesiumWriter;
import com.ht.cloud.utils.czml.writers.billboard.BillboardWriter;
import com.ht.cloud.utils.czml.writers.label.LabelWriter;
import com.ht.cloud.utils.czml.writers.path.SatellitePathWriter;
import com.ht.cloud.utils.czml.writers.position.SatellitePositionWriter;


/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-06-09
 **/
public class SatellitePacketWriter implements PacketWriter {
    private String id;
    private LabelWriter labelWriter;
    private BillboardWriter billboardWriter;
    private SatellitePositionWriter satellitePositionWriter;
    private SatellitePathWriter satellitePathWriter;

    public SatellitePacketWriter() {
    }

    @Override
    public void writePacket(CesiumStreamWriter cesiumStreamWriter, CesiumOutputStream cesiumOutputStream) {
        PacketCesiumWriter packetCesiumWriter = cesiumStreamWriter.openPacket(cesiumOutputStream);
        packetCesiumWriter.writeId(this.id);
        if (this.labelWriter != null) {
            this.labelWriter.writeLabel(packetCesiumWriter);
        }

        if (this.billboardWriter != null) {
            this.billboardWriter.writeBillboard(packetCesiumWriter);
        }

        if (this.satellitePositionWriter != null) {
            this.satellitePositionWriter.writeSatellitePositions(packetCesiumWriter);
        }

        if (this.satellitePathWriter != null) {
            this.satellitePathWriter.writeSatelliteOrbit(packetCesiumWriter);
        }

        packetCesiumWriter.close();
    }

    public void setId(String id) {
        this.id = id;
    }

    public void setLabelWriter(LabelWriter labelWriter) {
        this.labelWriter = labelWriter;
    }

    public void setBillboardWriter(BillboardWriter billboardWriter) {
        this.billboardWriter = billboardWriter;
    }

    public void setSatellitePositionWriter(SatellitePositionWriter satellitePositionWriter) {
        this.satellitePositionWriter = satellitePositionWriter;
    }

    public void setSatellitePathWriter(SatellitePathWriter satellitePathWriter) {
        this.satellitePathWriter = satellitePathWriter;
    }
}