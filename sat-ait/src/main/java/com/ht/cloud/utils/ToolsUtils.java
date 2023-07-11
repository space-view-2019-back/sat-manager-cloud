package com.ht.cloud.utils;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.collection.ListUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.poi.excel.BigExcelWriter;
import cn.hutool.poi.excel.ExcelUtil;
import cn.hutool.poi.excel.StyleSet;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.google.common.primitives.Bytes;
import com.ht.cloud.bo.ImportExcel;
import com.ht.cloud.bo.RequestSelectDetailData;
import com.ht.cloud.bo.TimeGroup;
import com.ht.cloud.constant.AitGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dto.PageDTO;
import com.ht.cloud.dto.frame.QueryFrameDTO;
import com.ht.cloud.entity.SDatablock;
import com.ht.cloud.enums.DataBasesType;
import com.ht.cloud.enums.ExcelJoinType;
import com.ht.cloud.enums.RequestSelectType;
import com.ht.cloud.vo.SelectVO;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.ArrayUtils;
import org.apache.poi.ss.formula.functions.T;
import org.apache.poi.xssf.streaming.SXSSFSheet;

import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletResponse;
import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;


@Slf4j
public class ToolsUtils {

    public static String getDataBasesLockName(DataBasesType dataBasesType,Long satelliteUID){
        return String.format("%s_%s",dataBasesType,satelliteUID);
    }

    public static String getAitCmdCode(Long satelliteUID, String code){
        return String.format("%s_%s_%s",RequestSelectType.CMD.getType(),satelliteUID,code);
    }

    public static String getAitParamCode(Long satelliteUID,String code){
        return String.format("%s_%s_%s",RequestSelectType.PAR.getType(),satelliteUID,code);
    }

    public static String extractAitCode(String id){
        return id.split(StrUtil.UNDERLINE)[2];
    }

    public static List<RequestSelectDetailData> filterAitIdList(List<String> idList, RequestSelectType type){
        if(CollectionUtil.isEmpty(idList)){
            return ListUtil.empty();
        }
        return idList.stream().filter(item-> type.getType().equals(item.substring(0,type.getType().length()))).map(item->{
           String[] idInfo = item.split("_");
            return RequestSelectDetailData.builder().styleCode(idInfo[1]).satCode(idInfo[2]).build();
        }).collect(Collectors.toList());
    }

    public static List<RequestSelectDetailData> filterAitIdList(List<String> idList,String satInfo, RequestSelectType type){
        if(CollectionUtil.isEmpty(idList)){
            return ListUtil.empty();
        }
        return idList.stream().filter(item-> {
            String[] idInfo = item.split("_");
                    return type.getType().equals(item.substring(0,type.getType().length())) && satInfo.equals(ServiceUtil.instance.getSatDescMap().get(String.valueOf(idInfo[1])));
                }
        ).map(item->{
            String[] idInfo = item.split("_");
            return RequestSelectDetailData.builder().styleCode(idInfo[1]).satCode(idInfo[2]).build();
        }).collect(Collectors.toList());
    }


    public static List<String> filterSatIdList(List<String> idList){
        return idList.stream().filter(item-> ServiceUtil.instance.isSatData(item)).collect(Collectors.toList());
    }

    public static List<String> filterNormalList(List<String> idList){
        return idList.stream().filter(item-> ServiceUtil.instance.isNormalData(item)).collect(Collectors.toList());
    }

    public static List<String> getIdList(List<SelectVO> idList){
        List<String> retList = new ArrayList<>();
        idList.forEach(item->{
            retList.add(item.getValue());
            if(CollectionUtil.isNotEmpty(item.getChildren())){
                List<String> appendList = getIdList(item.getChildren());
                if(CollectionUtil.isNotEmpty(appendList)){
                    retList.addAll(appendList);
                }
            }
        });
        return retList;
    }

    public static List<SelectVO> transList(List<SelectVO> idList){
        List<SelectVO> retList = new ArrayList<>();
        idList.forEach(item->{
            retList.add(item);
            if(CollectionUtil.isNotEmpty(item.getChildren())){
                List<SelectVO> appendList = transList(item.getChildren());
                if(CollectionUtil.isNotEmpty(appendList)){
                    retList.addAll(appendList);
                }
            }
        });
        return retList;
    }

    public static <T> PageDTO<T>  calcPageLimit(PageDTO pageDTO){
        return CommonUtil.calcPageLimit(pageDTO);
    }

    public static Map<String,SelectVO> transMap(List<SelectVO> idList){
        Map<String,SelectVO> retMap = new HashMap<>();
        idList.forEach(item->{
            retMap.put(item.getValue(),item);
            if(CollectionUtil.isNotEmpty(item.getChildren())){
                Map<String,SelectVO> appendMap = transMap(item.getChildren());
                if(CollectionUtil.isNotEmpty(appendMap)){
                    retMap.putAll(appendMap);
                }
            }
        });
        return retMap;
    }

    public static List<TimeGroup> groupTime(List<LocalDateTime> timeList, Integer joinTime) {
        List<TimeGroup> retList = new ArrayList<>();
        LocalDateTime startTime = timeList.get(0);
        TimeGroup group = TimeGroup.builder().startTime(startTime).build();
        for (int index = 1; index < timeList.size(); index++) {
            LocalDateTime curTime = timeList.get(index);
            if(LocalDateTimeUtil.between(startTime,curTime, ChronoUnit.SECONDS) > joinTime){
                group.setEndTime(curTime);
                retList.add(group);
                group = TimeGroup.builder().startTime(curTime).build();
            }
            startTime = curTime;
        }
        group.setEndTime(startTime.plusSeconds(joinTime));
        retList.add(group);
        return retList;
    }

    public static void transBinData(String dataJson,List<ImportExcel> excelCfg,String fileName, HttpServletResponse response){
        fileName =fileName + ".dat";
        JSONArray mainArray = JSONArray.parseArray(dataJson);
        AtomicInteger count = new AtomicInteger(0);
        byte[] dataByte = new byte[]{};
        for (int index = 0; index < mainArray.size(); index++) {
            JSONObject jsonObject = mainArray.getJSONObject(index);
            for (ImportExcel eCfg: excelCfg) {
                String mainField = eCfg.getFieldList().get(0);
                ExcelJoinType joinType = eCfg.getJoinType();
                switch (joinType) {
                    case EMPTY:
                        count.getAndIncrement();
                        dataByte = ArrayUtils.addAll(dataByte,(HexUtil.hexToBytes(getJsonValue(jsonObject, mainField, joinType.getJoinFmt()))));
                        break;
                }
            }
        }
        log.info("{} 导出数据{}条",fileName,count.get());
        try {
            ServletOutputStream out = response.getOutputStream();
            response.setContentType("application/bin;charset=UTF-8");
            response.setHeader("Content-Disposition", "attachment;filename=" + fileName);
            response.setHeader("File-Name", fileName);
            response.setHeader("Access-Control-Expose-Headers", "Content-Disposition,File-Name");
            out.write(dataByte);
            // 关闭输出Servlet流
            IoUtil.close(out);
        } catch (Exception e) {
            log.error("导出Excel错误",e);
        }
    }


    public static void transExcelFile(String dataJson,List<ImportExcel> excelCfg,String fileName,String tmpPath, HttpServletResponse response) {
//         dataJson = "[{\"id\":\"214323312\",\"stmStime\":\"2022-11-13 12:18:15.795\",\"stmItime\":\"2022-11-13 12:18:15.795\",\"stmCode\":\"BBB00001\",\"stmBin\":2,\"stmValue\":2,\"stmFlag\":48,\"satelliteDesc\":\"海南1号/批次1/海南1号_1\",\"paraDataGroup\":{},\"paraDataList\":[{\"id\":\"100001\",\"stmStime\":\"2022-11-13 12:18:16.122\",\"stmItime\":\"2022-11-13 12:18:16.122\",\"stmCode\":\"AAA00001\",\"stmBin\":1,\"stmValue\":1,\"stmFlag\":48},{\"id\":\"100002\",\"stmStime\":\"2022-11-13 12:18:16.122\",\"stmItime\":\"2022-11-13 12:18:16.122\",\"stmCode\":\"AAA00001\",\"stmBin\":1,\"stmValue\":1,\"stmFlag\":48},{\"id\":\"100003\",\"stmStime\":\"2022-11-13 12:18:16.122\",\"stmItime\":\"2022-11-13 12:18:16.122\",\"stmCode\":\"AAA00001\",\"stmBin\":1,\"stmValue\":1,\"stmFlag\":48}]},{\"stmItime\":\"2022-11-13 12:18:16.122\",\"satelliteDesc\":\"海南1号/批次1/海南1号_1\",\"paraDataGroup\":{\"AAA00001\":{\"id\":\"214322437\",\"stmStime\":\"2022-11-13 12:18:16.122\",\"stmItime\":\"2022-11-13 12:18:16.122\",\"stmCode\":\"AAA00001\",\"stmBin\":1,\"stmValue\":1,\"stmFlag\":48,\"paraDataGroup\":{}}}},{\"id\":\"214323312\",\"stmStime\":\"2022-11-13 12:18:15.795\",\"stmItime\":\"2022-11-13 12:18:15.795\",\"stmCode\":\"BBB00001\",\"stmBin\":2,\"stmValue\":2,\"stmFlag\":48,\"satelliteDesc\":\"海南1号/批次1/海南1号_1\"}]";
//          excelCfg = new ArrayList<>();
//        excelCfg.add(ImportExcel.builder().name("ID").fieldList(Arrays.asList("id")).joinType(ExcelJoinType.EMPTY).build());
//        excelCfg.add(ImportExcel.builder().name("groupID").fieldList(Arrays.asList("paraDataGroup:AAA00001:id")).joinType(ExcelJoinType.EMPTY).build());
//        excelCfg.add(ImportExcel.builder().name("时间").fieldList(Arrays.asList("stmStime")).joinType(ExcelJoinType.EMPTY).build());
//        excelCfg.add(ImportExcel.builder().name("描述").fieldList(Arrays.asList("stmStime","stmCode")).joinType(ExcelJoinType.ROW_BRACKETS_JOIN).build());
//        excelCfg.add(ImportExcel.builder().name("ID集合").fieldList(Arrays.asList("paraDataList:id,stmItime,stmValue")).joinType(ExcelJoinType.COLUMN_CR_JOIN).build());

        List<List<String>> rows = new ArrayList<>();
        List<String> headerRow = excelCfg.stream().map(item->item.getName()).collect(Collectors.toList());
        rows.add(headerRow);

        JSONArray mainArray = JSONArray.parseArray(dataJson);
        for (int index = 0; index < mainArray.size(); index++) {
            List<String> dataRow = new ArrayList<>();
            JSONObject jsonObject = mainArray.getJSONObject(index);
            excelCfg.forEach(eCfg->{
                String mainField = eCfg.getFieldList().get(0);
                ExcelJoinType joinType = eCfg.getJoinType();
                switch (joinType) {
                    case EMPTY:
                    case COLUMN_CR_JOIN:
                        dataRow.add(getJsonValue(jsonObject, mainField, joinType.getJoinFmt()));
                        break;
                    case ROW_BRACKETS_JOIN:
                        dataRow.add(String.format(
                                joinType.getJoinFmt(),
                                jsonObject.getString(mainField), jsonObject.getString(eCfg.getFieldList().get(1))));
                        break;
                }
            });
            rows.add(dataRow);
        }
        fileName =fileName + ".xlsx";
        log.info("{} 导出数据{}条",fileName,rows.size()-1);
        /* 设置Excel输出配置 */
        String tempFilePath = tmpPath + fileName;
        /* 通过工具类创建writer，默认创建xls格式 */
        File tempFile = new File(tempFilePath);// 创建这个file只是为了创建BigExcelWriter
        BigExcelWriter bigWriter = ExcelUtil.getBigWriter(tempFile);
        // 一次性写出内容，使用默认样式，强制输出标题
        bigWriter.write(rows, true);
        /* 计算列宽，列宽度自适应 */
        SXSSFSheet sheet = (SXSSFSheet) bigWriter.getSheet();
        sheet.trackAllColumnsForAutoSizing();
        bigWriter.autoSizeColumnAll();
        for (int i = 0; i < headerRow.size(); i++) {
            // 解决自动设置列宽中文失效的问题
            int lastRowNum = sheet.getLastRowNum();// 标题
            int firstRowNum = sheet.getFirstRowNum();// 内容
            int headerRowWidth = sheet.getColumnWidth(firstRowNum);
            int contentRowWidth = sheet.getColumnWidth(lastRowNum);
            int width = Math.max(headerRowWidth, contentRowWidth) * 20 / 10;
            sheet.setColumnWidth(i, Math.min(width, 65280));
        }
        /* 数据自动换行 */
        StyleSet styleSet = bigWriter.getStyleSet();
        styleSet.setWrapText();
        sheet.untrackAllColumnsForAutoSizing();
        /* 输出Excel字节流到页面， response为HttpServletResponse对象 */
        response.setContentType("application/vnd.ms-excel;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment;filename=" + fileName);
        response.setHeader("File-Name", fileName);
        response.setHeader("Access-Control-Expose-Headers", "Content-Disposition,File-Name");
        try {
            ServletOutputStream out = response.getOutputStream();
            bigWriter.flush(out, true);
            bigWriter.close();
            // 关闭输出Servlet流
            IoUtil.close(out);
        } catch (Exception e) {
            log.error("导出Excel错误",e);
        }finally {
            tempFile.deleteOnExit();
        }
    }

    private static String getJsonValue(JSONObject jsonObject,String filed,String joinChar){
        int index = filed.indexOf(StrUtil.COLON);
        if(index > 0){
            String nexFiled =  filed.substring(index+1),curFiled = filed.substring(0,index) ;
            Object object =  jsonObject.getInnerMap().get(curFiled);
            if(object instanceof  JSONObject){
                JSONObject checkObj =  (JSONObject) object;
                if(checkObj.size() > 0  ){
                    return getJsonValue(checkObj,nexFiled,joinChar);
                }
               return StrUtil.EMPTY;
            }else if(object instanceof  JSONArray){
                JSONArray checkArray =  (JSONArray) object;
                List<String> stringList = new ArrayList<>();
                for (int cIndex = 0; cIndex < checkArray.size(); cIndex++) {
                    JSONObject curObject = checkArray.getJSONObject(cIndex);
                    String[] filedArray = nexFiled.split(StrUtil.COMMA);
                    StringBuilder sb = new StringBuilder();
                    for (String getFiled: filedArray) {
                        sb.append(checkEmpty(curObject.getString(getFiled))).append(StrUtil.SPACE);
                    }
                    stringList.add(sb.toString());
                }
                return CollectionUtil.join(stringList,joinChar);
            }
        }
        return  checkEmpty(jsonObject.getString(filed));
    }

    private static String checkEmpty(String value){
        return StrUtil.isNotEmpty(value)?value:StrUtil.SPACE;
    }

}
