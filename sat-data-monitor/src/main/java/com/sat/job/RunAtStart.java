package com.sat.job;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.sat.etity.DatFileHandle;
import com.sat.utils.HWOBSUtil;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.CharsetUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {
	
	private List<DatFileHandle> fileHandleList = new ArrayList<>();
	private  ExecutorService newCachedThreadPool = Executors.newCachedThreadPool();
	private  Map<String, String> stationMap = new HashMap<>();
	private  ConcurrentHashMap<String, Boolean> handleMarkMap = new ConcurrentHashMap<>();
	private  Map<String, File> logPathMap = new HashMap<>();

	/**
	 * FTP 扫描文件
	 */
	@Scheduled(cron = "0/30 * * * * ?")
	public void scanFtpFile() {
		for (DatFileHandle fileHandle : fileHandleList) {
			if(ObjectUtil.isEmpty(handleMarkMap.get(fileHandle.getSatName()))) {
				try {
					handleMarkMap.put(fileHandle.getSatName(), true);
					startFileHandle(fileHandle);
				}catch (Exception e) {
					log.error(e.getMessage(),e);
				}
				handleMarkMap.remove(fileHandle.getSatName());
			}
		}
		
//		fileHandleList.forEach(fileHandle->{
//			newCachedThreadPool.execute(()->{
//				if(ObjectUtil.isEmpty(handleMarkMap.get(fileHandle.getSatName()))) {
//					try {
//						handleMarkMap.put(fileHandle.getSatName(), true);
//						startFileHandle(fileHandle);
//					}catch (Exception e) {
//						log.error(e.getMessage(),e);
//					}
//					handleMarkMap.remove(fileHandle.getSatName());
//				}
//			});
//		});
	}
	
	private void startFileHandle(DatFileHandle fileHandle) {
		File rootFile = new File(fileHandle.getSrcPath());
		File[] files = rootFile.listFiles();
		List<File> fileList = Arrays.asList(files);
		fileList.sort((a, b) -> a.compareTo(b));
		fileList.forEach(srcFile -> {
			if(!srcFile.getName().matches(fileHandle.getReg())) {
				return;
			}
			String[] fileNameArray = srcFile.getName().split("_");
			LocalDateTime fileTime = DateUtil.parseLocalDateTime(fileNameArray[3] + fileNameArray[4], "yyyyMMddHHmmss");
			// 在开始文件的后面，并且时间间隔相差XX秒
			LocalDateTime start = LocalDateTimeUtil.parse(FileUtil.readString(logPathMap.get(fileHandle.getSatName()), CharsetUtil.UTF_8), "yyyy-MM-dd HH:mm:ss");
			if (fileTime.isAfter(start)) {
				long betweenSeconds = Duration.between(fileTime, LocalDateTime.now()).getSeconds();
				if (betweenSeconds > fileHandle.getInsSecond()) {
					String stationName = stationMap.get(fileNameArray[1]);
					if (ObjectUtil.isEmpty(stationName)) {
						log.error("地面站未匹配上： " + stationName);
						FileUtil.writeString(LocalDateTimeUtil.formatNormal(fileTime), logPathMap.get(fileHandle.getSatName()), CharsetUtil.UTF_8);
						return;
					}
					String obsFilePath = fileHandle.getSatName()+"/"+srcFile.getName();
					if(HWOBSUtil.hasObjectMetadata("data-transmission-raw-data",obsFilePath)) {
						log.info("OBS 上已经存在" + srcFile.getName());
						FileUtil.writeString(LocalDateTimeUtil.formatNormal(fileTime), logPathMap.get(fileHandle.getSatName()), CharsetUtil.UTF_8);
						return;
					}
					log.info("开始上传文件{} 至OBS#{}",srcFile.getPath(),obsFilePath);
					HWOBSUtil.multipartUpload("data-transmission-raw-data", obsFilePath, srcFile);
					log.info("OBS上传文件完成",obsFilePath);
					//需要复制
					if(StrUtil.isNotEmpty(fileHandle.getCopyPath())) {
						String fileName = String.format("XMU_%s_%s_%s_%s_%s_%s_%s.dat", fileNameArray[3].substring(0, 4),
								fileNameArray[3].substring(4, 6), fileNameArray[3].substring(6, 8),
								fileNameArray[4].substring(0, 2), fileNameArray[4].substring(2, 4),
								fileNameArray[3].substring(4, 6), stationName);
						String outPath = fileHandle.getCopyPath() + File.separator + fileName;
						log.info("【{}】开始复制文件{}==>>>",fileHandle.getSatName(),srcFile.getName(),fileName);
						File outFile = new File(outPath);
						boolean isCanCopy = !outFile.exists();
						/* 文件存在，对比文件大小是否一致 */
						if (!isCanCopy) {
							/* 不一致，文件没有存完整，移除再复制 */
							if (outFile.length() < srcFile.length()) {
								isCanCopy = true;
								log.info("旧文件不完整，移除");
								outFile.delete();
							}
						}
						if (isCanCopy) {
							try {
								log.info("开始复制：" + srcFile.getName() + "至 " + outFile.getName());
								InputStream input5 = new FileInputStream(srcFile.getPath());
								OutputStream out2 = new FileOutputStream(outFile.getPath());
								byte[] dataBytes = new byte[1024 * 5];
								int index;
								while ((index = input5.read(dataBytes)) != -1) {
									out2.write(dataBytes);
								}
								out2.flush();
								input5.close();
								out2.close();
							} catch (Exception e) {
								e.printStackTrace();
								log.error("出现了意外");
							}
							log.info("{} 复制完成 ##{}！！",srcFile.getName(),fileName);
						}
					}
					FileUtil.writeString(LocalDateTimeUtil.formatNormal(fileTime), logPathMap.get(fileHandle.getSatName()), CharsetUtil.UTF_8);
				}
			}
		});
	}


	@Override
	public void run(ApplicationArguments args) throws Exception {
		initStationMap();
		initFileHandleConfig();
		initFileHandleTime();
	}

	private void initFileHandleConfig() {
	    String sourcePath = getSourcePath();
		File cfgFile = new File(sourcePath+File.separator+"sys_cfg.txt");
		log.info("加载配置文件{}",cfgFile.getPath());
		String defCfg = "[{\"srcPath\":\"G:\\\\share\\\\xmu_dec\",\"satName\":\"XMU1\",\"copyPath\":\"G:\\\\share\\\\xmu_dec\\\\test\",\"reg\":\"XMU_[0-9]{8}_SC_[0-9]{8}_[0-9]{6}.*.dat\",\"insSecond\":7200}]";
		if(!cfgFile.exists() || cfgFile.length() == 0 ) {
			log.info("未找到配置文件，初始化配置文件》》》{}",cfgFile.getPath());
			FileUtil.writeString(defCfg, cfgFile, CharsetUtil.UTF_8);
		}
		String sysCfg = FileUtil.readString(cfgFile, CharsetUtil.UTF_8);
		fileHandleList = JSONUtil.toList(sysCfg, DatFileHandle.class);
		log.info("加载配置完成");
	}

	private void initStationMap() {
		log.info("====初始化地面站配置====");
		stationMap.put("21520067", "ASBJ");
		stationMap.put("21520022", "JH");
		stationMap.put("21520011", "ZW");
		stationMap.put("21520062", "QTH");
		stationMap.put("21520013", "ZW");
		stationMap.put("01100501", "JHZ-3");
		stationMap.put("01100102", "JH-1.8（BX）");
		stationMap.put("20000013", "XMU");
		stationMap.put("21520063", "QTH");
		stationMap.put("20100101", "KEL-1.8（BX）");
		stationMap.put("06100103", "QTH-1.8Z3（BX）");
		stationMap.put("21520031", "FZ");
		stationMap.put("06100104", "QTH-2.5Z4（BX）");
		stationMap.put("0C100101", "SJZ-7.5（KNY）");
		stationMap.put("21520021", "JH");
		stationMap.put("02300301", "KTY-SYZ");
		stationMap.put("21520041", "SY");
		stationMap.put("13300301", "KTY-MYZ");
		stationMap.put("21520051", "HEB");
		stationMap.put("06100101", "QTH-1.8Z1（BX）");
		stationMap.put("06100102", "QTH-1.8Z2（BX）");
		stationMap.put("1A300101", "KTY-KSZ");
		stationMap.put("22100101", "TZ");
		stationMap.put("1D200101", "SDHN-1");
		stationMap.put("1E300101", "CD");
		log.info(JSONUtil.toJsonStr(stationMap));
	}

	private void initFileHandleTime() {
		fileHandleList.forEach(fileHandle->{
		    String sourcePath = getSourcePath();
			File logFile = new File(sourcePath+File.separator+"log"+File.separator+fileHandle.getSatName()+"_log.txt");
			log.info("加载日志文件{}",logFile.getPath());
			if(!logFile.exists()
					|| logFile.length() == 0) {
				log.info("{} 未找到日志文件，初始化日志文件》》》{}",fileHandle.getSatName(),logFile.getPath());
				FileUtil.writeString(LocalDateTimeUtil.formatNormal(LocalDateTime.now().minusDays(15)), logFile, CharsetUtil.UTF_8);
			}
			logPathMap.put(fileHandle.getSatName(), logFile);
			log.info("{} 文件日志加载完成",fileHandle.getSatName());
		});
	}
	
	private String getSourcePath() {
	    String path =   this.getClass().getProtectionDomain().getCodeSource().getLocation().getPath();
	    log.info("程序路径》》》{}",path);
	    path = path.replaceAll("file:", "");
	    int jarIndex = path.indexOf(".jar");
	    if(jarIndex > -1) {
	        path = path.substring(0,jarIndex);
	        log.info("jar路径》》》{}",path);
	        path = path.substring(0,path.lastIndexOf("/"));
	        log.info("jar目录》》》{}",path);
	    }
	    return path;
	}
	
}
