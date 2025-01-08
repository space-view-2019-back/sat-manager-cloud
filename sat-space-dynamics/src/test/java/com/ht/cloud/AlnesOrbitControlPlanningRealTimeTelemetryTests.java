package com.ht.cloud;

import com.ht.cloud.alnes.orbitraisingpropulsioncontrol.model.InputParameters;
import com.ht.cloud.alnes.orbitraisingpropulsioncontrol.model.PlanningResult;
import com.ht.cloud.alnes.orbitraisingpropulsioncontrol.model.RealTimeTelemetryInputParameters;
import com.ht.cloud.model.bo.KeplerianElements;
import com.ht.cloud.model.bo.geo.StationVisibilityResult;
import com.ht.cloud.model.bo.gnss.GnssPvtData;
import com.ht.cloud.model.entity.BStation;
import com.ht.cloud.model.vo.TimeRangeVO;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.GnssStationVisibilityAnalysisUtil;
import com.ht.cloud.utils.OrekitUtil;
import com.ht.cloud.utils.date.AbsoluteDateUtil;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: 定推进时长升轨控制规划的基于实时遥测自主规划的测试类
 * @author: JiachengLai
 * @create: 2024-10-15
 **/
@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class AlnesOrbitControlPlanningRealTimeTelemetryTests {

    public static void main(String[] args) {
        OrekitUtil.init();

        // 用户界面输入这些参数，并保存到数据库中
        RealTimeTelemetryInputParameters telemetryInputParameters = mockUserConfiguration();

        // 当地面系统收到卫星遥测时，获取控制四类的GNSS数据传入，这里模拟第一次收到GNSS数据的圈次
        List<GnssPvtData> gnssPvtDataList = mockGnssDataList0924();

        // TODO：开始判断是否需要推进（变轨）


        // 收到第一条GNSS数据的时候就使用GNSS数据分析未来2天对济南站的可见性情况，
        GnssPvtData gnssPvtData = gnssPvtDataList.getFirst();
        BStation station = telemetryInputParameters.getBStation();
        // 可见性分析未来两天地面站接收情况
        List<StationVisibilityResult> visiblePlans = GnssStationVisibilityAnalysisUtil.analyseWithGnss(gnssPvtData, station, gnssPvtData.getGnssTime(), gnssPvtData.getGnssTime().plusDays(2));
        // 剔除不满足最短可见时长的圈次
        visiblePlans.removeIf(item -> item.getDuration() < telemetryInputParameters.getGroundMinVisibleTime());
        // 可见情况划分周期，间隔时间超过9小时为1个周期
        List<List<StationVisibilityResult>> groupedVisiblePlans = groupByStartTime(visiblePlans);
        // 打印各个周期的弧段信息
        printGroupedVisibilityResults(groupedVisiblePlans);
        log.info("总可见次数: {}", visiblePlans.size());

        // 找到规划参考测控弧段索引
        List<Integer> referenceControlArcIndexes = findReferenceControlArcIndexes(visiblePlans);

        // 获取定推进时长升轨控制规划的规划时间范围
        Integer initialTimeDelay = telemetryInputParameters.getInitialTimeDelay();
        Integer finalTimeAdvance = telemetryInputParameters.getFinalTimeAdvance();
        List<TimeRangeVO> planTimeRangeList = new ArrayList<>();
        for (int i = 0; i < referenceControlArcIndexes.size() - 1; i++) {
            StationVisibilityResult startVisibleResult = visiblePlans.get(referenceControlArcIndexes.get(i));
            StationVisibilityResult endVisibleResult = visiblePlans.get(referenceControlArcIndexes.get(i + 1));

            TimeRangeVO timeRange = new TimeRangeVO();
            timeRange.setStartTime(startVisibleResult.getEndTime().plusMinutes(initialTimeDelay).minusSeconds(1));
            timeRange.setEndTime(endVisibleResult.getStartTime().minusMinutes(finalTimeAdvance));
            planTimeRangeList.add(timeRange);
        }

        // 根据定推进时长升轨控制规划的规划时间范围进行定推进时长升轨控制规划
        planTimeRangeList.forEach(planTimeRange -> {
            // 将telemetryInputParameters转换为InputParameters
            LocalDateTime baseTime = DateUtil.toLocalDateTime("2017-01-01 08:00:00");
            InputParameters inputParameters = telemetryInputParameters.convertToInputParameters(gnssPvtData);
            inputParameters.setBaseTime(baseTime);

            KeplerianElements keplerianElements = KeplerianElements.getKeplerianElements(gnssPvtData, AbsoluteDateUtil.utc8ToAbsoluteDate(gnssPvtData.getGnssTime()));

            keplerianElements.printElements();

            inputParameters.setOrbitalEpochTime(Duration.between(baseTime, gnssPvtData.getGnssTime()).getSeconds());
            inputParameters.setKeplerianElements(keplerianElements);

            inputParameters.setPlannedStartTime(Duration.between(baseTime, planTimeRange.getStartTime()).getSeconds());
            inputParameters.setPlannedEndTime(Duration.between(baseTime, planTimeRange.getEndTime()).getSeconds());

            List<PlanningResult> telemetryPackages = PlanningResult.generateTelemetryPackages(inputParameters);
            System.out.println();
        });
    }

    /**
     * 模拟用户输入配置参数
     */
    public static RealTimeTelemetryInputParameters mockUserConfiguration() {
        // 参数源于《（公开）组网卫星星座部署规划软件测试算例20240925V1》文件
        return RealTimeTelemetryInputParameters.builder()
                .satelliteCode("CS201")
                .satelliteIdentifier("0x1234")
                .satelliteMass(138.0)
                .propellantMass(3.8)
                .thrust(9.0)
                .specificImpulse(1250.0)
                .propulsionModeSwitchTime(300)
                .singlePropulsionDuration(30)
                .referenceSemiMajorAxis(7353.137)
                .targetSemiMajorAxisOffset(-0.5)
                .groundName("济南站")
                .groundStationLongitude(117.33)
                .groundStationLatitude(36.62)
                .groundStationAltitude(290.0)
                .groundMinElevationAngle(5.0)
                .groundMinVisibleTime(4)
                .planningControlCycleCount(1)
                .initialControlSegment(1)
                .initialTimeDelay(20)
                .finalControlSegment(1)
                .finalTimeAdvance(20)
                .referenceCoordinateSystem(1)
                .build();
    }

    /**
     * 2024/9/24 8:30:00~2024/9/24 8:38:10期间的模拟GNSS遥测数据如下表所示
     */
    public static List<GnssPvtData> mockGnssDataList0924() {
        // 初始化二维数组，将所有数据按行存入
        String[][] gnssDataArray = {
                {"2024/09/24 08:30:00", "-1660.827", "4174.996", "5406.403", "-6.91834", "-0.0013", "-2.1132"},
                {"2024/09/24 08:30:08", "-1716.113", "4174.865", "5389.299", "-6.90297", "-0.03128", "-2.16275"},
                {"2024/09/24 08:30:16", "-1771.273", "4174.495", "5371.799", "-6.88714", "-0.06128", "-2.21214"},
                {"2024/09/24 08:30:24", "-1826.306", "4173.885", "5353.905", "-6.87084", "-0.09129", "-2.26137"},
                {"2024/09/24 08:30:32", "-1881.206", "4173.035", "5335.618", "-6.85407", "-0.12132", "-2.31043"},
                {"2024/09/24 08:30:40", "-1935.97", "4171.944", "5316.939", "-6.83684", "-0.15135", "-2.35932"},
                {"2024/09/24 08:30:48", "-1990.594", "4170.613", "5297.869", "-6.81914", "-0.18139", "-2.40804"},
                {"2024/09/24 08:30:56", "-2045.075", "4169.042", "5278.411", "-6.80099", "-0.21145", "-2.45658"},
                {"2024/09/24 08:31:04", "-2099.408", "4167.23", "5258.564", "-6.78237", "-0.2415", "-2.50494"},
                {"2024/09/24 08:31:12", "-2153.591", "4165.178", "5238.332", "-6.76329", "-0.27157", "-2.55312"},
                {"2024/09/24 08:31:20", "-2207.62", "4162.885", "5217.715", "-6.74376", "-0.30163", "-2.60111"},
                {"2024/09/24 08:31:28", "-2261.49", "4160.351", "5196.715", "-6.72377", "-0.3317", "-2.64891"},
                {"2024/09/24 08:31:36", "-2315.199", "4157.578", "5175.333", "-6.70332", "-0.36176", "-2.69652"},
                {"2024/09/24 08:31:44", "-2368.742", "4154.563", "5153.571", "-6.68242", "-0.39182", "-2.74392"},
                {"2024/09/24 08:31:52", "-2422.116", "4151.308", "5131.431", "-6.66107", "-0.42188", "-2.79113"},
                {"2024/09/24 08:32:00", "-2475.318", "4147.813", "5108.914", "-6.63927", "-0.45194", "-2.83813"},
                {"2024/09/24 08:32:08", "-2528.344", "4144.077", "5086.021", "-6.61701", "-0.48199", "-2.88492"},
                {"2024/09/24 08:32:16", "-2581.189", "4140.101", "5062.755", "-6.59432", "-0.51202", "-2.9315"},
                {"2024/09/24 08:32:24", "-2633.851", "4135.885", "5039.118", "-6.57117", "-0.54205", "-2.97787"},
                {"2024/09/24 08:32:32", "-2686.327", "4131.429", "5015.11", "-6.54758", "-0.57207", "-3.02401"},
                {"2024/09/24 08:32:40", "-2738.611", "4126.732", "4990.734", "-6.52355", "-0.60207", "-3.06994"},
                {"2024/09/24 08:32:48", "-2790.702", "4121.796", "4965.992", "-6.49908", "-0.63206", "-3.11564"},
                {"2024/09/24 08:32:56", "-2842.596", "4116.619", "4940.885", "-6.47417", "-0.66202", "-3.16111"},
                {"2024/09/24 08:33:04", "-2894.288", "4111.203", "4915.415", "-6.44882", "-0.69197", "-3.20635"},
                {"2024/09/24 08:33:12", "-2945.775", "4105.548", "4889.584", "-6.42303", "-0.72191", "-3.25136"},
                {"2024/09/24 08:33:20", "-2997.055", "4099.653", "4863.394", "-6.39682", "-0.75181", "-3.29612"},
                {"2024/09/24 08:33:28", "-3048.123", "4093.519", "4836.846", "-6.37017", "-0.7817", "-3.34065"},
                {"2024/09/24 08:33:36", "-3098.977", "4087.146", "4809.944", "-6.34309", "-0.81156", "-3.38493"},
                {"2024/09/24 08:33:44", "-3149.612", "4080.534", "4782.688", "-6.31558", "-0.84139", "-3.42896"},
                {"2024/09/24 08:33:52", "-3200.025", "4073.684", "4755.081", "-6.28765", "-0.87119", "-3.47274"},
                {"2024/09/24 08:34:00", "-3250.213", "4066.595", "4727.125", "-6.25929", "-0.90096", "-3.51626"},
                {"2024/09/24 08:34:08", "-3300.172", "4059.268", "4698.822", "-6.23051", "-0.93071", "-3.55953"},
                {"2024/09/24 08:34:16", "-3349.9", "4051.704", "4670.173", "-6.20132", "-0.96041", "-3.60253"},
                {"2024/09/24 08:34:24", "-3399.392", "4043.902", "4641.182", "-6.1717", "-0.99008", "-3.64528"},
                {"2024/09/24 08:34:32", "-3448.646", "4035.863", "4611.85", "-6.14167", "-1.01972", "-3.68775"},
                {"2024/09/24 08:34:40", "-3497.658", "4027.586", "4582.179", "-6.11122", "-1.04931", "-3.72995"},
                {"2024/09/24 08:34:48", "-3546.425", "4019.074", "4552.171", "-6.08037", "-1.07887", "-3.77188"},
                {"2024/09/24 08:34:56", "-3594.943", "4010.325", "4521.829", "-6.0491", "-1.10838", "-3.81354"},
                {"2024/09/24 08:35:04", "-3643.209", "4001.34", "4491.155", "-6.01743", "-1.13785", "-3.85491"},
                {"2024/09/24 08:35:12", "-3691.221", "3992.119", "4460.151", "-5.98535", "-1.16728", "-3.896"},
                {"2024/09/24 08:35:20", "-3738.974", "3982.663", "4428.82", "-5.95287", "-1.19665", "-3.93681"},
                {"2024/09/24 08:35:28", "-3786.465", "3972.973", "4397.163", "-5.91999", "-1.22598", "-3.97733"},
                {"2024/09/24 08:35:36", "-3833.692", "3963.048", "4365.184", "-5.88671", "-1.25526", "-4.01755"},
                {"2024/09/24 08:35:44", "-3880.652", "3952.889", "4332.883", "-5.85304", "-1.28449", "-4.05748"},
                {"2024/09/24 08:35:52", "-3927.34", "3942.496", "4300.265", "-5.81897", "-1.31366", "-4.09711"},
                {"2024/09/24 08:36:00", "-3973.754", "3931.87", "4267.33", "-5.78451", "-1.34277", "-4.13645"},
                {"2024/09/24 08:36:08", "-4019.891", "3921.012", "4234.082", "-5.74967", "-1.37183", "-4.17548"},
                {"2024/09/24 08:36:16", "-4065.748", "3909.921", "4200.523", "-5.71444", "-1.40084", "-4.2142"},
                {"2024/09/24 08:36:24", "-4111.321", "3898.599", "4166.656", "-5.67882", "-1.42978", "-4.25261"},
                {"2024/09/24 08:36:32", "-4156.608", "3887.045", "4132.482", "-5.64283", "-1.45865", "-4.29072"},
                {"2024/09/24 08:36:40", "-4201.605", "3875.26", "4098.005", "-5.60645", "-1.48747", "-4.3285"},
                {"2024/09/24 08:36:48", "-4246.31", "3863.246", "4063.227", "-5.5697", "-1.51622", "-4.36597"},
                {"2024/09/24 08:36:56", "-4290.72", "3851.001", "4028.151", "-5.53258", "-1.5449", "-4.40312"},
                {"2024/09/24 08:37:04", "-4334.83", "3838.527", "3992.778", "-5.49509", "-1.57351", "-4.43995"},
                {"2024/09/24 08:37:12", "-4378.64", "3825.825", "3957.112", "-5.45722", "-1.60206", "-4.47645"},
                {"2024/09/24 08:37:20", "-4422.145", "3812.895", "3921.156", "-5.419", "-1.63053", "-4.51262"},
                {"2024/09/24 08:37:28", "-4465.343", "3799.737", "3884.911", "-5.38041", "-1.65892", "-4.54846"},
                {"2024/09/24 08:37:36", "-4508.231", "3786.352", "3848.381", "-5.34146", "-1.68725", "-4.58397"},
                {"2024/09/24 08:37:44", "-4550.805", "3772.741", "3811.569", "-5.30215", "-1.71549", "-4.61914"},
                {"2024/09/24 08:37:52", "-4593.064", "3758.905", "3774.476", "-5.26249", "-1.74366", "-4.65397"},
                {"2024/09/24 08:38:00", "-4635.004", "3744.843", "3737.106", "-5.22248", "-1.77174", "-4.68847"},
                {"2024/09/24 08:38:08", "-4676.623", "3730.557", "3699.462", "-5.18212", "-1.79975", "-4.72261"}
        };

        // 将数组数据转换为GnssPvtData列表
        List<GnssPvtData> gnssPvtDataList = new ArrayList<>();
        for (String[] gnssDataInfo : gnssDataArray) {
            GnssPvtData gnssPvtData = new GnssPvtData();
            gnssPvtData.setGnssTime(DateUtil.toLocalDateTime(gnssDataInfo[0], "yyyy/MM/dd HH:mm:ss"))
                    .setPositionX(Double.parseDouble(gnssDataInfo[1]) * 1000.0)
                    .setPositionY(Double.parseDouble(gnssDataInfo[2]) * 1000.0)
                    .setPositionZ(Double.parseDouble(gnssDataInfo[3]) * 1000.0)
                    .setVelocityX(Double.parseDouble(gnssDataInfo[4]) * 1000.0)
                    .setVelocityY(Double.parseDouble(gnssDataInfo[5]) * 1000.0)
                    .setVelocityZ(Double.parseDouble(gnssDataInfo[6]) * 1000.0);
            gnssPvtDataList.add(gnssPvtData);
        }
        return gnssPvtDataList;
    }

    /**
     * 查找规划参考测控弧段的索引
     * <p>
     * 该方法将根据每个记录的开始时间，计算相邻记录之间的时间间隔。
     * 如果时间间隔大于 9 小时，则认为该记录属于“规划参考测控弧段”，并返回其索引。
     *
     * @param sortedResults 包含多个StationVisibilityResult对象的列表
     * @return 符合条件的索引列表
     */
    public static List<Integer> findReferenceControlArcIndexes(List<StationVisibilityResult> sortedResults) {
        List<Integer> referenceArcIndexes = new ArrayList<>();

        // 将首条数据也视为测控参考弧段
        referenceArcIndexes.add(0);

        /* 遍历排序后的数据，找到间隔大于 9 小时的记录 */
        for (int i = 1; i < sortedResults.size(); i++) {
            StationVisibilityResult current = sortedResults.get(i);
            StationVisibilityResult previous = sortedResults.get(i - 1);

            // 计算两个时间的间隔
            Duration duration = Duration.between(previous.getStartTime(), current.getStartTime());

            // 如果间隔大于 9 小时（540 分钟），则该记录为规划参考测控弧段
            if (duration.toMinutes() > 540) {
                referenceArcIndexes.add(i);
            }
        }

        // 返回符合条件的索引
        return referenceArcIndexes;
    }

    /**
     * 将StationVisibilityResult对象的List根据开始时间正序排序，
     * 并按照前后结果开始时间间隔大于9小时分组。
     *
     * @param visibilityResults 输入的StationVisibilityResult列表
     * @return 分组后的List<List < StationVisibilityResult>>
     */
    public static List<List<StationVisibilityResult>> groupByStartTime(List<StationVisibilityResult> visibilityResults) {
        // 按开始时间正序排序
        List<StationVisibilityResult> sortedList = visibilityResults.stream()
                .sorted(Comparator.comparing(StationVisibilityResult::getStartTime))
                .toList();

        // 初始化结果分组列表
        List<List<StationVisibilityResult>> result = new ArrayList<>();
        List<StationVisibilityResult> currentGroup = new ArrayList<>();

        for (StationVisibilityResult current : sortedList) {
            if (!currentGroup.isEmpty()) {
                StationVisibilityResult last = currentGroup.getLast();
                // 检查当前对象和上一个对象的开始时间间隔是否大于9小时
                long hoursBetween = ChronoUnit.HOURS.between(last.getStartTime(), current.getStartTime());
                if (hoursBetween > 9) {
                    // 如果间隔大于9小时，先将当前分组加入结果集，然后创建新分组
                    result.add(new ArrayList<>(currentGroup));
                    currentGroup.clear();
                }
            }

            // 将当前对象加入当前分组
            currentGroup.add(current);
        }

        // 将最后一个分组加入结果集
        if (!currentGroup.isEmpty()) {
            result.add(currentGroup);
        }

        return result;
    }

    /**
     * 输出每个周期的可见性分析结果，字段信息合并到一行展示，
     * 不同周期之间用分割线分隔，并标明当前是第几个周期的第几个可见性分析结果。
     *
     * @param groupedResults 分组后的List<List<StationVisibilityResult>>
     */
    public static void printGroupedVisibilityResults(List<List<StationVisibilityResult>> groupedResults) {
        int cycleIndex = 1; // 周期计数器
        for (List<StationVisibilityResult> group : groupedResults) {
            log.info("--------------------");
            log.info("第 {} 个周期：", cycleIndex);
            int resultIndex = 1; // 当前周期内结果计数器
            for (StationVisibilityResult result : group) {
                log.info("周期 {} 的第 {} 个可见性分析结果: 开始时间: {}, 结束时间: {}, 持续时间: {} 分钟, 最大仰角: {} 度",
                        cycleIndex,
                        resultIndex,
                        DateUtil.formatByDefault(result.getStartTime()),
                        DateUtil.formatByDefault(result.getEndTime()),
                        result.getDuration(),
                        result.getMaxElevation());
                resultIndex++;
            }
            cycleIndex++;
        }
    }

}
