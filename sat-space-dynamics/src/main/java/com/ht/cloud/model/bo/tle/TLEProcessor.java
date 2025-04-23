package com.orbitmonitor.tle;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.orekit.data.DataContext;
import org.orekit.data.DataProvidersManager;
import org.orekit.data.DirectoryCrawler;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * TLE数据处理器
 * 使用Orekit库处理TLE数据并计算轨道参数
 */
public class TLEProcessor {
    private static final Logger logger = LoggerFactory.getLogger(TLEProcessor.class);
    private final Frame inertialFrame;
    private TLE tle;
    private TLEPropagator propagator;

    public TLEProcessor() {
        initializeOrekit();
        this.inertialFrame = FramesFactory.getEME2000();
    }

    /**
     * 从文件加载TLE数据
     * @param tleFile TLE文件路径
     * @throws Exception 如果加载过程中发生错误
     */
    public void loadTLEFromFile(String tleFile) throws Exception {
        List<String> lines = Files.readAllLines(Paths.get(tleFile));
        if (lines.size() < 3) {
            throw new IllegalArgumentException("Invalid TLE file format: file must contain at least 3 lines");
        }

        // TLE格式包含卫星名称和两行轨道要素
        String line1 = lines.get(1).trim();
        String line2 = lines.get(2).trim();

        this.tle = new TLE(line1, line2);
        this.propagator = TLEPropagator.selectExtrapolator(tle);
        
        logger.info("Successfully loaded TLE data for satellite {}", tle.getSatelliteNumber());
    }

    /**
     * 计算指定时间的卫星位置
     * @param date 指定时间
     * @return 卫星在EME2000坐标系中的位置向量（单位：米）
     */
    public Vector3D getPosition(AbsoluteDate date) {
        if (propagator == null) {
            throw new IllegalStateException("TLE data not loaded. Call loadTLEFromFile first.");
        }
        return propagator.getPVCoordinates(date, inertialFrame).getPosition();
    }

    /**
     * 计算指定时间的卫星速度
     * @param date 指定时间
     * @return 卫星在EME2000坐标系中的速度向量（单位：米/秒）
     */
    public Vector3D getVelocity(AbsoluteDate date) {
        if (propagator == null) {
            throw new IllegalStateException("TLE data not loaded. Call loadTLEFromFile first.");
        }
        return propagator.getPVCoordinates(date, inertialFrame).getVelocity();
    }

    /**
     * 获取TLE数据中的轨道周期（分钟）
     * @return 轨道周期
     */
    public double getOrbitalPeriod() {
        if (tle == null) {
            throw new IllegalStateException("TLE data not loaded. Call loadTLEFromFile first.");
        }
        return tle.getRevolutionNumberAtEpoch() * 24.0 * 60.0;
    }

    /**
     * 初始化Orekit库
     */
    private void initializeOrekit() {
        try {
            // 使用指定的Orekit数据路径
            String orekitDataPath = "./dat/orekit-data";
            File orekitData = new File(orekitDataPath);
            
            if (!orekitData.exists()) {
                // 如果目录不存在，创建它
                if (!orekitData.mkdirs()) {
                    logger.error("无法创建Orekit数据目录: {}", orekitData.getAbsolutePath());
                    throw new RuntimeException("无法创建Orekit数据目录");
                }
                logger.warn("已创建Orekit数据目录: {}。请下载并放置Orekit数据文件到此目录。", 
                          orekitData.getAbsolutePath());
                throw new RuntimeException("Orekit数据文件未找到。请从Orekit网站下载数据文件。");
            }

            logger.info("使用Orekit数据目录: {}", orekitData.getAbsolutePath());
            DataProvidersManager manager = DataContext.getDefault().getDataProvidersManager();
            manager.addProvider(new DirectoryCrawler(orekitData));
        } catch (Exception e) {
            logger.error("Orekit初始化失败: {}", e.getMessage());
            throw new RuntimeException("Orekit初始化失败", e);
        }
    }

    /**
     * 获取已加载的TLE对象
     * @return TLE对象
     */
    public TLE getTLE() {
        return tle;
    }

    /**
     * 获取TLE传播器
     * @return TLE传播器
     */
    public TLEPropagator getPropagator() {
        return propagator;
    }
} 