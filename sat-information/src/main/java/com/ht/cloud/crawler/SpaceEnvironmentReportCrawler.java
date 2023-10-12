package com.ht.cloud.crawler;

import com.ht.cloud.model.bo.DingTalkMessage;
import com.ht.cloud.model.entity.BDingTalkRobot;
import com.ht.cloud.utils.MarkdownUtil;
import com.ht.cloud.utils.RobotHelperUtil;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2023-10-12
 **/
@Slf4j
public class SpaceEnvironmentReportCrawler {
    /**
     * 文章Map
     */
    private static Map<String, String> reportMap = new LinkedHashMap<>();

    static {
        try {
            reportMap = crawler();
            // reportMap.remove(reportMap.keySet().toArray()[0]); // 模拟数据更新
        } catch (Exception e) {
            log.error("爬取空间环境周报异常！");
            e.printStackTrace();
        }
    }

    public static void main(String[] args) throws Exception {
        checkUpdate();
    }

    public static void checkUpdate() {
        try {
            Map<String, String> newContentMap = crawler();
            String newReportTitle = newContentMap.keySet().stream().findFirst().get();
            if (reportMap.containsKey(newReportTitle)) {
                // do nothing
                log.info("未发现新发布的空间环境周报！最近文章:{}", newReportTitle);
                return;
            }
            /* 发现新文章，更新缓存并进行钉钉提醒 */
            // 钉钉提醒
            String newReportLink = newContentMap.get(newReportTitle);
            notifyByDingTalk(newReportTitle, newReportLink);
            // 更新缓存
            reportMap = newContentMap;
        } catch (Exception e) {
            e.printStackTrace();
            warningByDingTalk();
        }
        System.out.println();
    }

    public static void warningByDingTalk() {
        String webhook = "https://oapi.dingtalk.com/robot/send?access_token=51acf58f61664bd76bf24fb6a9caf342acd100229a91f93ed51ebaf9770826aa",
                signKey = "SEC1bc0199802576d377e24d769a2b46e547cd4a13701e399c5f3e9d0cd83435ae9";
        DingTalkMessage msg = new DingTalkMessage();
        msg.setTitle("空间环境周报爬虫异常");
        msg.setContent("空间环境周报爬虫异常！！！！");
        msg.setLevel(0);
        msg.setIsAtAll(false);
        List<String> mobileList = new ArrayList<>();
        msg.setMobileList(mobileList);
        BDingTalkRobot robot = new BDingTalkRobot();
        robot.setWebhook(webhook);
        robot.setSignKey(signKey);
        robot.setLevel(0);
        RobotHelperUtil.sendMessageByMarkdown(msg, robot);
    }

    public static void notifyByDingTalk(String title, String link) {
        String webhook = "https://oapi.dingtalk.com/robot/send?access_token=2df7e522c61f139aff22ed8c02599e2b646390b7cdca15d9952ef9d75f5de837",
                signKey = "SECfa45d6bad915bfd8faecc52e33e6bcde1bff9ce039cd83cc42cb7f7d9045ab1a";

        // String webhook = "https://oapi.dingtalk.com/robot/send?access_token=6a91a989fb056978264c568dded96d6f34d0d97ab6e1d21f16cee979fe05f766",
        //         signKey = "SEC06730ffd09ec2c4318f7a1878727de120f3355cd28affd05449c85315704cbee";
        DingTalkMessage msg = new DingTalkMessage();
        msg.setTitle("发现新发布空间环境周报");
        msg.setContent("链接：" + MarkdownUtil.generateLink(title, link));
        msg.setLevel(0);
        msg.setIsAtAll(false);
        List<String> mobileList = new ArrayList<>();
        msg.setMobileList(mobileList);
        BDingTalkRobot robot = new BDingTalkRobot();
        robot.setWebhook(webhook);
        robot.setSignKey(signKey);
        robot.setLevel(0);
        RobotHelperUtil.sendMessageByMarkdown(msg, robot);
    }

    public static Map<String, String> crawler() throws Exception {
        Document doc = Jsoup.connect("https://mp.weixin.qq.com/mp/appmsgalbum?__biz=MzA4MTQwMTUxOA==&action=getalbum&album_id=2757262903459921923&scene=173&from_msgid=2650111251&from_itemidx=1&count=3&nolastread=1#wechat_redirect/").get();
        Elements reportElements = doc.select(".album__list-item");
        Map<String, String> reportMap = new LinkedHashMap<>();
        for (Element element : reportElements) {
            String title = element.attr("data-title");
            String link = element.attr("data-link");
            reportMap.put(title, link);
        }
        return reportMap;
    }
}
