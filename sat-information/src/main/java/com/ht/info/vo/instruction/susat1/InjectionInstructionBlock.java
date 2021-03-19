package com.ht.info.vo.instruction.susat1;

import com.ht.info.enums.DataTransmissionTypeEnum;
import com.ht.info.utils.DateUtil;
import com.ht.info.utils.StrUtil;
import lombok.Data;
import lombok.extern.log4j.Log4j;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * @program: sat_manager
 * @description: 苏丹一号注入数据遥控帧中的"遥控注入数据"
 * @author: JiachengLai
 * @create: 2020-08-20
 **/

@Log4j
@Data
public class InjectionInstructionBlock {
    private String header; // 主导头
    private String dataField; // 数据域
    private String errorControlCode; // 差错控制域（主导头与数据域中数据按字求异或和）

    public InjectionInstructionBlock() {
    }

    public InjectionInstructionBlock(String dataField) {
        int length = dataField.length();
        this.header = dataField.substring(0, 10);
        this.dataField = dataField.substring(10, length - 4);
        this.errorControlCode = dataField.substring(length - 4, length);
    }

    /**
     * 生成数传指令
     */
    public void generateDataTransmissionIns(LocalDateTime start, LocalDateTime end, DataTransmissionTypeEnum type) {
        this.header = "03A240FF00";
        /* 基准时间 */
        LocalDateTime base = DateUtil.toLocalDateTime("2012-07-01 00:00:00", "yyyy-MM-dd HH:mm:ss");
        /* 转UTC */
        start = start.minusHours(8);
        end = end.minusHours(8);
        /* 计算星上时间 */
        long startTime = (long) (Duration.between(base, start).toMillis() / 1e3);
        long endTime = (long) (Duration.between(base, end).toMillis() / 1e3);
        /* 计算完毕星上时间，转回北京时间 */
        int endHour = end.plusHours(8).getHour();
        /* 设置公共部分数传命令 */
        // 数传开始前执行的指令
        List<IndirectInstruction> beginInsList = new ArrayList<IndirectInstruction>() {{
            add(new IndirectInstruction("340DAAAA", startTime - 181, "禁止对日对地定向自主切换"));
            add(new IndirectInstruction("3405AAAA", startTime - 180, "运行对地定向模式"));
            add(new IndirectInstruction("0A14AAAA", startTime - 90, "数传压缩5V上电"));
            add(new IndirectInstruction("460166AA", startTime - 85, "数传压缩通信使能"));
            add(new IndirectInstruction("0A12AAAA", startTime - 52, "数传基带5V上电"));
            add(new IndirectInstruction("460066AA", startTime - 42, "数传基带通信使能"));
            add(new IndirectInstruction("0A16AAAA", startTime - 40, "数传射频上电（电源主份）"));
            add(new IndirectInstruction("0605AAAA", startTime - 36, "数传速率切至25Mbps"));
            add(new IndirectInstruction("0601AAAA", startTime - 34, "数传下行发射开启"));
        }};
        // 数传结束时候执行的指令
        List<IndirectInstruction> finishInsList = new ArrayList<IndirectInstruction>() {{
            add(new IndirectInstruction("0E16AAAA", endTime, "压缩单元固存停止回放"));
            add(new IndirectInstruction("0602AAAA", endTime + 2, "数传下行发射关闭"));
            add(new IndirectInstruction("4601AA99", endTime + 3, "数传压缩通信禁止"));
            add(new IndirectInstruction("4600AA99", endTime + 4, "数传基带通信禁止"));
            add(new IndirectInstruction("0A17AAAA", endTime + 5, "数传射频断电（电源主份）"));
            add(new IndirectInstruction("0A15AAAA", endTime + 6, "数传压缩5v断电"));
            add(new IndirectInstruction("0A13AAAA", endTime + 7, "数传基带5v断电"));
            add(new IndirectInstruction("340CAAAA", endTime + 8, "运行对日对地定向"));
        }};
        switch (type) {
            case SEQUENTIAL_PLAYBACK:
                if (endHour >= 4 && endHour < 16) { // 顺序回放数传(白天4:00-15:59)
                    this.dataField = "809A0013";
                    beginInsList.add(new IndirectInstruction("0E14AAAA", startTime, "数传回放模式-顺序回放"));
                    finishInsList.add(1, new IndirectInstruction("3404AAAA", endTime + 1, "运行对日定向模式"));
                } else { // 顺序回放数传(夜晚16:00-3:59)
                    this.dataField = "80920012";
                    beginInsList.add(new IndirectInstruction("0E14AAAA", startTime, "数传回放模式-顺序回放"));
                }
                break;
            case VIDEO_PLAYBACK:
                if (endHour >= 4 && endHour < 16) { // 视频回放数传(白天4:00-15:59)
                    this.dataField = "809A0013";
                    beginInsList.add(new IndirectInstruction("0E13AAAA", startTime, "数传回放模式-视频回放"));
                    finishInsList.add(1, new IndirectInstruction("3404AAAA", endTime + 1, "运行对日定向模式"));
                } else { // 视频回放数传(夜晚16:00-3:59)
                    this.dataField = "80920012";
                    beginInsList.add(new IndirectInstruction("0E13AAAA", startTime, "数传回放模式-视频回放"));
                }
                break;
            default:
                throw new RuntimeException("无此数传模式！");
        }

        /* 指令生成 */
        StringBuilder stringBuilder = new StringBuilder(this.dataField);
        beginInsList.forEach(item -> {
            stringBuilder.append(genProgCtrlInsItem(item.getExecTime(), item.getCode()));
        });
        finishInsList.forEach(item -> {
            stringBuilder.append(genProgCtrlInsItem(item.getExecTime(), item.getCode()));
        });
        /* 指令补A */
        this.dataField = StrUtil.padAfter(stringBuilder.toString(), 249 << 1, 'A');
        /* 计算差错控制域 */
        this.errorControlCode = calcErrorControlCode(this.header + this.dataField);
    }

    /**
     * 根据时间、间接指令生成程控指令item
     */
    public String genProgCtrlInsItem(long satelliteTime, String indirectIns) {
        return StrUtil.padPre(Long.toHexString(satelliteTime).toUpperCase()
                , 8, '0') + indirectIns;
    }

    /**
     * 计算累加校验和
     */
    public String calcErrorControlCode(String origin) {
        int totalSingle = 0;
        int len = origin.length();
        int index = 0;
        while (index < len) {
            // 双字节累加
            String s1 = origin.substring(index, index + 4);
            totalSingle = totalSingle ^ Integer.parseInt(s1, 16);
            index += 4;
        }

        /* 取低2字节 */
        int mod1 = totalSingle & 0xFFFF;

        String modHex = Integer.toHexString(mod1).toUpperCase();
        return StrUtil.padPre(modHex, 4, '0');
    }

    @Override
    public String toString() {
        return this.header + this.dataField + this.errorControlCode;
    }

    public static void main(String[] args) {
        LocalDateTime b = DateUtil.toLocalDateTime("2020-12-08 12:00:00", "yyyy-MM-dd HH:mm:ss");
        LocalDateTime c = DateUtil.toLocalDateTime("2020-12-09 12:00:00", "yyyy-MM-dd HH:mm:ss");
        InjectionInstructionBlock block = new InjectionInstructionBlock();
        block.generateDataTransmissionIns(b, c, DataTransmissionTypeEnum.VIDEO_PLAYBACK);
        String s = block.toString();
        System.out.println(s);

        // InjectionInstructionBlock injectionInstructionBlock = new InjectionInstructionBlock(s);
        // System.out.println(injectionInstructionBlock);
    }
}