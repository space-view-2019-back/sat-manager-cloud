package com.ht.cloud.utils;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.*;

/**
 * @program: sat-manager-cloud-dev
 * @description: 华为语音通知工具类
 * @author: JiachengLai
 * @create: 2024-11-08
 **/
public class HWVoiceNotifyUtil {
    /**
     * 接口返回值
     */
    private static String status = "";
    /**
     * 接口返回码
     */
    private static String resultCode = "";
    /**
     * 接口返回描述
     */
    private static String resultDesc = "";
    /**
     * 语音通知接口返回值
     */
    private static String sessionId = "";
    /**
     * 语音通知业务类实体
     */
    private static VoiceNotify callNotifyAPI = new VoiceNotify();
    /**
     * 调用接口成功标识
     */
    private static final String SUCCESS = "200";

    public static void main(String args[]) throws Exception {
        try {
            // TODO 程序前端要求发起语音通知呼叫,首先使用getplayInfo构造构造playInfoList参数,然后调用doCallNotify方法.
            // 以下代码仅供调试使用,实际开发时请删除
            // 构造playInfoList参数
            List<Map<String, Object>> playInfoList = new ArrayList<>();
            // 使用音频文件作为第一段放音内容
            // playInfoList.add(callNotifyAPI.getPlayInfo("test.wav"));
            // 使用v2.0版本接口的语音通知模板作为第二段放音内容
            String templateId = "80999346df104adcaaf8e14b884d4219";
            // ${TIME}，${TXT_32}星座${TXT_32}卫星检测到${TXT_32}类型${TXT_32}故障，${TXT_32}
            // List<String> templateParas = Arrays.asList(DateUtil.format(LocalDateTime.now(), "HH:mm:ss"), "天目", "天目01星", "轻度故障", "G0903：相机电流异常", "系统将自动处置，请及时关注！");
            List<String> templateParas = Arrays.asList(DateUtil.format(LocalDateTime.now(), "HH:mm:ss"), "天目", "天目02星", "关键性故障", "E0001：能源安全异常", "请立即介入处置！");
            playInfoList.add(callNotifyAPI.getPlayInfo(templateId, templateParas));
            // 调用doCallNotify方法
            HWVoiceNotifyUtil.doCallNotify("+8675532961993", "+8619879999088", playInfoList);
            if (status.contains(SUCCESS)) {
                System.out.println(status);
                System.out.println(resultCode + " " + resultDesc);
                System.out.println("The session id is: " + sessionId);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        // TODO 需要接收状态和话单时,请参考"呼叫状态和话单通知API"接口实现状态通知和话单的接收和解析
        // HostingVoiceEventDemoImpl
    }

    /**
     * 前端需要发起语音通知呼叫时,调用此方法
     * 该示例只仅体现必选参数,可选参数根据接口文档和实际情况配置.
     *
     * @param displayNbr   主叫号码
     * @param calleeNbr    被叫号码
     * @param playInfoList 播放信息列表
     */
    public static void doCallNotify(String displayNbr, String calleeNbr, List<Map<String, Object>> playInfoList) {
        boolean retry;
        do {
            try {
                status = callNotifyAPI.callNotifyAPI(displayNbr, calleeNbr, playInfoList);
                if (status.contains(SUCCESS)) {
                    retry = false;
                    // 调用成功,记录返回的信息.
                    resultCode = callNotifyAPI.getResponsePara("resultcode");
                    resultDesc = callNotifyAPI.getResponsePara("resultdesc");
                    sessionId = callNotifyAPI.getResponsePara("sessionId");
                } else {
                    retry = true;
                    // 调用失败,获取错误码和错误描述.
                    resultCode = callNotifyAPI.getResponsePara("resultcode");
                    resultDesc = callNotifyAPI.getResponsePara("resultdesc");
                    // 处理错误
                    HWVoiceNotifyUtil.processError();
                }
            } catch (Exception e) {
                retry = true;
                e.printStackTrace();
            }
        } while (retry);
    }

    /**
     * 当API的返回值不是200时,处理错误.
     */
    private static void processError() {
        // TODO 根据错误码和错误码描述处理问题
        // 以下代码仅供调试使用,实际开发时请删除
        System.out.println(status);
        System.out.println(resultCode + " " + resultDesc);
        System.exit(-1);
    }
}

@Getter
@Setter
@NoArgsConstructor
class VoiceNotify {
    /**
     * 语音通知API的调用地址
     */
    private String urlCallNotify = "https://rtccall.cn-north-1.myhuaweicloud.cn:443/rest/httpsessions/callnotify/v2.0";
    /**
     * 接口响应的消息体
     */
    private Map<String, String> responseBody = new HashMap<>();

    @SuppressWarnings("unchecked")

    /**
     * 调用语音通知API
     * 该示例只仅体现必选参数,可选参数根据接口文档和实际情况配置. 该示例不体现参数校验,请根据各参数的格式要求自行实现校验功能.
     * @param displayNbr 主叫号码
     * @param calleeNbr 被叫号码
     * @param playInfoList 播放信息列表，最大个数为5的放音内容参数列表,每个放音内容参数以Map<String,Object>格式存储，放音内容参数的构造方法请参考getplayInfo方法
     * @return 响应状态
     * @throws Exception 异常信息
     */
    public String callNotifyAPI(String displayNbr, String calleeNbr, List<Map<String, Object>> playInfoList) throws Exception {
        // 请求Headers
        Map<String, String> headerMap = new HashMap<>();
        headerMap.put("Content-Type", "application/json;charset=UTF-8");
        headerMap.put("Authorization", "AKSK realm=\"SDP\",profile=\"UsernameToken\",type=\"Appkey\"");
        // 为了省钱，用的綦江语音通知应用
        headerMap.put("X-AKSK", buildAKSKHeader("Yl92g0hOmdKO7NN4j7KIVqO826yE", "3zxJnfkCVJCM6Rih9RNC1GlVkQj3"));
        // SatellitePlatform应用，暂时未绑定号码
        // headerMap.put("X-AKSK", buildAKSKHeader("Kd8V49tJ2084bWV4f2uU72mJqS8U", "b6isrCh8hTPx0rrba7BRbTCdts63"));

        // 构造消息体
        Map<String, Object> bodys = new HashMap<>();
        bodys.put("displayNbr", displayNbr);// 主叫用户手机终端的来电显示号码。
        bodys.put("calleeNbr", calleeNbr);// 发起呼叫时所拨打的被叫号码。
        bodys.put("playInfoList", playInfoList);// 播放信息列表，最大支持5个，每个播放信息携带的参数都可以不相同。
        String jsonRequest = JacksonUtil.toJsonString(bodys);

        // 使用Hutool发起POST请求
        HttpResponse response = HttpRequest.post(urlCallNotify)
                .addHeaders(headerMap)
                .body(jsonRequest)
                .execute();

        // 响应的消息体写入responseBody
        responseBody = JacksonUtil.parseObject(response.body(), responseBody.getClass());

        // 返回响应的状态码
        return String.valueOf(response.getStatus());
    }

    /**
     * 构造playInfoList中携带的放音内容参数
     * 使用语音文件或者v1.0版本接口的TTS文本作为放音内容
     *
     * @param fileOrTTS 文件名或TTS文本
     * @return 放音内容参数
     */
    public Map<String, Object> getPlayInfo(String fileOrTTS) {
        Map<String, Object> body = new HashMap<>();
        // 音频文件只支持wave格式,文件名以.wav结尾
        if (fileOrTTS.endsWith(".wav")) {
            body.put("notifyVoice", fileOrTTS);
        } else {
            System.out.println("Only .wav file is supported.");
        }
        return body;
    }

    /**
     * 构造playInfoList中携带的放音内容参数
     * 使用v2.0版本接口的TTS模板作为放音内容
     *
     * @param templateId    模板ID
     * @param templateParas 模板参数
     * @return 放音内容参数
     */
    public Map<String, Object> getPlayInfo(String templateId, List<String> templateParas) {
        Map<String, Object> bodys = new HashMap<>();
        bodys.put("templateId", templateId);
        bodys.put("templateParas", templateParas);
        return bodys;
    }

    /**
     * 获取响应消息体中的单个参数
     *
     * @param paraName 参数名称
     * @return 参数值
     */
    public String getResponsePara(String paraName) {
        return this.responseBody.get(paraName);
    }


    /**
     * 生成AK/SK认证请求头
     *
     * @param appId  应用ID
     * @param secret 应用Secret
     * @return 认证请求头信息
     */
    public static String buildAKSKHeader(String appId, String secret) {
        try {
            // 生成随机数，长度为1~128位，可包含数字和大小写字母
            String nonce = generateNonce();

            // 生成当前UTC时间戳，格式为yyyy-MM-dd'T'HH:mm:ss'Z'
            String created = generateUTCTime();

            // 计算PasswordDigest，使用HMAC-SHA256算法，输入为Password、Nonce和Created的字符串拼接
            String passwordDigest = generatePasswordDigest(secret, nonce, created);

            // 构建最终的请求头格式
            return String.format("UsernameToken Username=\"%s\", PasswordDigest=\"%s\", Nonce=\"%s\", Created=\"%s\"", appId, passwordDigest, nonce, created);
        } catch (Exception e) {
            throw new RuntimeException("生成AK/SK请求头时出错", e);
        }
    }

    /**
     * 生成随机数，长度为1~128位
     *
     * @return 随机数字符串
     */
    private static String generateNonce() {
        int length = (int) (Math.random() * 128) + 1;
        StringBuilder nonce = new StringBuilder(length);
        String characters = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        for (int i = 0; i < length; i++) {
            nonce.append(characters.charAt((int) (Math.random() * characters.length())));
        }
        return nonce.toString();
    }

    /**
     * 生成UTC时间字符串，格式为yyyy-MM-dd'T'HH:mm:ss'Z'
     *
     * @return UTC时间字符串
     */
    public static String generateUTCTime() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");
        sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
        return sdf.format(new Date());
    }

    /**
     * 使用HMAC-SHA256算法生成PasswordDigest
     *
     * @param secret  应用Secret
     * @param nonce   随机数
     * @param created 创建时间
     * @return 生成的PasswordDigest
     * @throws Exception 加密异常
     */
    private static String generatePasswordDigest(String secret, String nonce, String created) throws Exception {
        String data = nonce + created;
        Mac sha256Hmac = Mac.getInstance("HmacSHA256");
        SecretKeySpec secretKey = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        sha256Hmac.init(secretKey);
        byte[] digestBytes = sha256Hmac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(digestBytes);
    }
}
