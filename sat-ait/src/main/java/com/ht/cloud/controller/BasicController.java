package com.ht.cloud.controller;

import cn.hutool.core.util.ObjectUtil;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.ht.cloud.annotation.AitRequest;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.ImportExcelConfig;
import com.ht.cloud.dto.QuerySatelliteDataDTO;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import com.ht.cloud.vo.SelectVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;


@Slf4j
@RestController
@RequestMapping("/basic")
public class BasicController {

    /**
     * 型号，批次，卫星列表
     * @return
     */
    @AitRequest
    @GetMapping("/getStyleBatchSateliteList")
    public CommonResponse<List<SelectVO>> getStyleBatchSateliteList() {
        return null;
    }

    /**
     * 卫星,包列表
     * @return
     */
    @AitRequest
    @PostMapping("/getPackageList")
    public CommonResponse<List<SelectVO>> getPackageList(@Valid @RequestBody QuerySatelliteDataDTO query) {
        return null;
    }

    /**
     * 卫星,包列表
     * @return
     */
    @AitRequest
    @GetMapping("/getPackageTree")
    public CommonResponse<List<SelectVO>> getPackageTree() {
        return null;
    }

    /**
     * 卫星,指令参数列表
     * @return
     */
    @AitRequest
    @PostMapping("/getCmdList")
    public CommonResponse<List<SelectVO>> getInsCodeList(@Valid @RequestBody QuerySatelliteDataDTO query) {
        return null;
    }

    /**
     * 卫星,包,参数列表
     * @return
     */
    @AitRequest
    @PostMapping("/getParamsList")
    public CommonResponse<List<SelectVO>> getParamsList(@Valid @RequestBody QuerySatelliteDataDTO query) {
        return null;
    }

    /**
     * 卫星,包,参数列表
     * @return
     */
    @AitRequest
    @PostMapping("/getComParamTree")
    public CommonResponse<List<SelectVO>> getComParamTree(@Valid @RequestBody QuerySatelliteDataDTO query) {
        return null;
    }

    @PostMapping("/importExcel")
    public void importExcel(@Valid @RequestBody ImportExcelConfig config, HttpServletResponse response) {
        CommonResponse<Object> responseInfo =  importData(config);
        if(responseInfo.isStatus()){
            String jsonData = JacksonUtil.toJsonString(responseInfo.getInfo());
            if(StrUtil.isNotEmpty(config.getDataFiled())){
                JSONObject jsonObject = null;
                if(StrUtil.LEFT_BRACKET.equals(jsonData.substring(0,1))){
                    jsonObject =JSONArray.parseArray(jsonData).getJSONObject(0);
                }else{
                    jsonObject = JSONObject.parseObject(jsonData);
                }
                jsonData = jsonObject.getString(config.getDataFiled());
            }
            if(StrUtil.isNotEmpty(jsonData)){
               ToolsUtils.transExcelFile(jsonData,config.getExcelCfgList(),config.getFileName(),ServiceUtil.instance.getTempPath(),response);
            }
        }
    }


    @PostMapping("/importBin")
    public void importBin(@Valid @RequestBody ImportExcelConfig config, HttpServletResponse response) {
        CommonResponse<Object> responseInfo =  importData(config);
        if(responseInfo.isStatus()){
            String jsonData = JacksonUtil.toJsonString(responseInfo.getInfo());
            if(StrUtil.isNotEmpty(config.getDataFiled())){
                JSONObject jsonObject = JSONObject.parseObject(jsonData);
                jsonData = jsonObject.getString(config.getDataFiled());
            }
            if(StrUtil.isNotEmpty(jsonData)){
                ToolsUtils.transBinData(jsonData,config.getExcelCfgList(),config.getFileName(),response);
            }
        }
    }

    @AitRequest
    public CommonResponse<Object> importData(ImportExcelConfig config) {
        return null;
    }


    @RequestMapping("/downloadBin")
    public void download(@RequestParam String name,@RequestParam String data, HttpServletResponse response) {
        String filePath = ServiceUtil.instance.getTempPath()+name+".dat";
        File file = new File(filePath);
        FileUtil.writeBytes(HexUtil.hexToBytes(data),file);
        downloadFile(file,response);
    }

    private void downloadFile(File file, HttpServletResponse response) {
            try {
                InputStream ins = new FileInputStream(file);
                String fileName = file.getName();
                // 设置文件ContentType类型,自动判断下载文件类型
                response.setCharacterEncoding("utf-8");
                // 设置文件头
                response.setHeader("Content-Disposition", "attachment;filename=" + fileName);
                response.setContentType("application/x-msdownload");
                response.setHeader("File-Name", fileName);
                response.setHeader("Access-Control-Expose-Headers", "Content-Disposition,File-Name");
                OutputStream os = response.getOutputStream();
                byte[] b = new byte[10240];
                int len;
                while ((len = ins.read(b)) > 0) {
                    os.write(b, 0, len);
                }
                os.flush();
                os.close();
                ins.close();
            } catch (Exception ioe) {
                log.error(ioe.getMessage(),ioe);
             }finally {
                file.deleteOnExit();
            }
    }

}
