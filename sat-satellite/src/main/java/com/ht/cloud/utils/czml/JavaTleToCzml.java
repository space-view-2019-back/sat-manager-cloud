package com.ht.cloud.utils.czml;

import cesiumlanguagewriter.CesiumOutputStream;
import cesiumlanguagewriter.CesiumStreamWriter;
import com.ht.cloud.utils.czml.util.ColorGenerator;
import com.ht.cloud.utils.czml.writers.billboard.BillboardWriter;
import com.ht.cloud.utils.czml.writers.billboard.DefaultBillboardInfoProvider;
import com.ht.cloud.utils.czml.writers.label.DefaultLabelInfoProvider;
import com.ht.cloud.utils.czml.writers.label.LabelWriter;
import com.ht.cloud.utils.czml.writers.packet.DocumentPacketInfoProvider;
import com.ht.cloud.utils.czml.writers.packet.DocumentPacketWriter;
import com.ht.cloud.utils.czml.writers.packet.SatellitePacketWriter;
import com.ht.cloud.utils.czml.writers.path.SatellitePathWriter;
import com.ht.cloud.utils.czml.writers.path.TlePathInfoProvider;
import com.ht.cloud.utils.czml.writers.position.SatellitePositionWriter;
import com.ht.cloud.utils.czml.writers.position.TlePositionProvider;
import gov.sandia.phoenix.elements.tle.TLE;
import gov.sandia.phoenix.propagators.sgp4.WGS84;
import org.springframework.boot.Banner.Mode;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import scala.Some;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

public class JavaTleToCzml implements CommandLineRunner {
    public JavaTleToCzml() {
    }

    @Override
    public void run(String... args) throws Exception {
        String[] var10000 = new String[]{"#39add1", "#3079ab", "#c25975", "#e15258", "#f9845b", "#838cc7", "#7d669e", "#53bbb4", "#51b46d", "#e0ab18", "#637a91", "#f092b0", "#b7c0c7"};
        String fileName = "tles.txt";
        if (args.length > 0) {
            fileName = args[0];
        }

        List<String> tleFileLines = (List) Files.lines(Paths.get(fileName)).collect(Collectors.toList());
        StringWriter stringWriter = new StringWriter();
        CesiumOutputStream cesiumOutputStream = new CesiumOutputStream(stringWriter);
        cesiumOutputStream.setPrettyFormatting(true);
        cesiumOutputStream.writeStartSequence();
        CesiumStreamWriter cesiumStreamWriter = new CesiumStreamWriter();
        DocumentPacketWriter documentPacketWriter = new DocumentPacketWriter();
        documentPacketWriter.setPacketInfoProvider(new DocumentPacketInfoProvider());
        documentPacketWriter.writePacket(cesiumStreamWriter, cesiumOutputStream);
        Date startDate = new Date();
        Date endDate = new Date(startDate.getTime() + 86400000L);

        for (int i = 0; i < tleFileLines.size(); i += 3) {
            String packetId = String.valueOf(i + 1);
            String name = (String) tleFileLines.get(i);
            String tleLine1 = (String) tleFileLines.get(i + 1);
            String tleLine2 = (String) tleFileLines.get(i + 2);
            TLE tle = new TLE(new Some(name), tleLine1, tleLine2, WGS84.getInstance());
            LabelWriter labelWriter = new LabelWriter();
            DefaultLabelInfoProvider defaultLabelInfoProvider = new DefaultLabelInfoProvider();
            defaultLabelInfoProvider.setTextProperty(name);
            labelWriter.setLabelInfoProvider(defaultLabelInfoProvider);
            BillboardWriter billboardWriter = new BillboardWriter();
            DefaultBillboardInfoProvider defaultBillboardInfoProvider = new DefaultBillboardInfoProvider();
            if (i > 0) {
                defaultBillboardInfoProvider.setImageReferenceString("1#billboard.image");
            }

            billboardWriter.setBillboardInfoProvider(defaultBillboardInfoProvider);
            SatellitePositionWriter satellitePositionWriter = new SatellitePositionWriter();
            TlePositionProvider tlePositionProvider = new TlePositionProvider();
            tlePositionProvider.setTle(tle);
            tlePositionProvider.setStartDate(startDate);
            tlePositionProvider.setEndDate(endDate);
            tlePositionProvider.setTimeStep(300);
            satellitePositionWriter.setPositionProvider(tlePositionProvider);
            SatellitePathWriter satelliteOrbitWriter = new SatellitePathWriter();
            TlePathInfoProvider tlePathInfoProvider = new TlePathInfoProvider();
            tlePathInfoProvider.setTle(tle);
            tlePathInfoProvider.setStartDate(startDate);
            tlePathInfoProvider.setWidthProperty(1.0D);
            tlePathInfoProvider.setResolutionProperty(120.0D);
            tlePathInfoProvider.setColorProperty(ColorGenerator.getRandomColor());
            tlePathInfoProvider.setShowProperty(true);
            satelliteOrbitWriter.setPathInfoProvider(tlePathInfoProvider);
            SatellitePacketWriter satellitePacketWriter = new SatellitePacketWriter();
            satellitePacketWriter.setId(packetId);
            satellitePacketWriter.setLabelWriter(labelWriter);
            satellitePacketWriter.setBillboardWriter(billboardWriter);
            satellitePacketWriter.setSatellitePositionWriter(satellitePositionWriter);
            satellitePacketWriter.setSatellitePathWriter(satelliteOrbitWriter);
            satellitePacketWriter.writePacket(cesiumStreamWriter, cesiumOutputStream);
        }

        cesiumOutputStream.writeEndSequence();
        PrintWriter out = new PrintWriter("satellites.czml");
        Throwable var36 = null;

        try {
            out.println(stringWriter.toString());
        } catch (Throwable var33) {
            var36 = var33;
            throw var33;
        } finally {
            if (out != null) {
                if (var36 != null) {
                    try {
                        out.close();
                    } catch (Throwable var32) {
                        var36.addSuppressed(var32);
                    }
                } else {
                    out.close();
                }
            }

        }

        System.exit(0);
    }
}
