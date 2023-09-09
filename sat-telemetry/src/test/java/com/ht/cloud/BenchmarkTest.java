package com.ht.cloud;

import com.ht.cloud.utils.ByteUtil;
import com.ht.cloud.utils.FileUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.TelemetryUtil;
import lombok.extern.slf4j.Slf4j;
import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.results.format.ResultFormatType;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;

import java.nio.charset.StandardCharsets;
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
    static String frame = "1ACFFC1D86D50735B405035417E0C200000019E0C200000005000010C005003B05A700400040EC2100000000FF0000002020A0A0A0200000200000000000000000660000000000000000000000E0209F9F9F9F9F9F9F9FA0000000000020C0050012000807410100000000211000000000D109096C0013C002004E09030930029600250029088A000C08A608B00660066608AA000A0228000A000A000A010400F400030003049F000E000B000B02CF000300030003000007050019002400030003000300900600002E000023C0020013000B07FE010000000000000000000000000000000004C00200320000000000000000000000000000000E000B200000000000007E020000000000000006000000000000000000000000007800000019C004000F000000000000000000000000000020000018C004000F00001000000000000000000000002000AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA064";
    static String bin = HexUtil.hex2Bin(frame);
    String xorKey = "09D7";
    String xorKeyBin = HexUtil.hex2Bin(xorKey);
    static byte[] bytes;

    static {
        bytes = FileUtil.readString("E:\\Download\\钉钉登录配置.docx", StandardCharsets.UTF_8).getBytes(StandardCharsets.UTF_8);
    }

    public static byte[] byteArray = ByteUtil.subByLength(HexUtil.hexToBytes(frame), 0, 510);

    @Benchmark
    public void test1() throws Exception {
        TelemetryUtil.calculateChecksum(byteArray);
    }

    @Benchmark
    public void test2() throws Exception {
        TelemetryUtil.calculateChecksum(byteArray);
    }

    public static void main(String[] args) throws Exception {
        Options opts = new OptionsBuilder()
                .include(BenchmarkTest.class.getSimpleName())
                .resultFormat(ResultFormatType.JSON)
                .build();
        new Runner(opts).run();
    }
}