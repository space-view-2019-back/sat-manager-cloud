package com.ht.cloud;

import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.OrekitUtil;
import com.ht.cloud.utils.VisibleAreaAnalysisUtil;
import lombok.extern.slf4j.Slf4j;
import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.results.format.ResultFormatType;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Fork(1)
@State(Scope.Thread)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Warmup(iterations = 4, time = 1, timeUnit = TimeUnit.SECONDS)
@Measurement(iterations = 3, time = 1, timeUnit = TimeUnit.SECONDS)
@Threads(2)
@Slf4j
public class BenchmarkTest {
    static {
        OrekitUtil.init();
    }

    @Benchmark
    public void test1() throws Exception {
        BTle tle = new BTle();
        tle.setTleLine1("1 48840U 21050A   21255.77103516 -.00000073  00000-0  00000+0 0  9997");
        tle.setTleLine2("2 48840  97.5063 325.5982 0010495 312.2947 165.8383 15.23923616 14251");

        List<double[][]> analysis = VisibleAreaAnalysisUtil.analysis(
                0.0,
                1.2708, 0.2,
                tle,
                DateUtil.toLocalDateTime("2021-09-10 00:00:00"),
                DateUtil.toLocalDateTime("2021-09-10 01:00:00"),
                2);
    }

    @Benchmark
    public void test2() throws Exception {
        BTle tle = new BTle();
        tle.setTleLine1("1 48840U 21050A   21255.77103516 -.00000073  00000-0  00000+0 0  9997");
        tle.setTleLine2("2 48840  97.5063 325.5982 0010495 312.2947 165.8383 15.23923616 14251");

        List<double[][]> analysis = VisibleAreaAnalysisUtil.analysisImpr(
                0.0,
                1.2708, 0.2,
                tle,
                DateUtil.toLocalDateTime("2021-09-10 00:00:00"),
                DateUtil.toLocalDateTime("2021-09-10 01:00:00"),
                100);
    }

    public static void main(String[] args) throws Exception {
        Options opts = new OptionsBuilder()
                .include(BenchmarkTest.class.getSimpleName())
                .resultFormat(ResultFormatType.JSON)
                .build();
        new Runner(opts).run();
    }
}