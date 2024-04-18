package com.ht.cloud.utils;

import com.ht.cloud.factory.CachedThreadPoolSingleton;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.crypto.engines.SM4Engine;
import org.bouncycastle.crypto.modes.CBCBlockCipher;
import org.bouncycastle.crypto.paddings.PaddedBufferedBlockCipher;
import org.bouncycastle.crypto.params.KeyParameter;
import org.bouncycastle.crypto.params.ParametersWithIV;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.util.encoders.Hex;

import java.security.Security;
import java.util.Base64;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Slf4j
public class Sm4Util {

    // 128位密钥
    private static String key = "27130672167184321641971891021038";
    private static String ivString = "79507533407443081726987757583583";
    private static final byte[] keyBytes = Hex.decode(key);
    private static final byte[] iv = Hex.decode(ivString);

    private static final ThreadLocal<PaddedBufferedBlockCipher> CIPHER_THREAD_LOCAL = ThreadLocal.withInitial(() -> {
        try {
            Security.addProvider(new BouncyCastleProvider());
            CBCBlockCipher cbcBlockCipher = new CBCBlockCipher(new SM4Engine());
            PaddedBufferedBlockCipher cipher = new PaddedBufferedBlockCipher(cbcBlockCipher);
            return cipher;
        } catch (Exception e) {
            throw new RuntimeException("Failed to initialize cipher", e);
        }
    });

    private static final Lock lock = new ReentrantLock();

    public static String encrypt(String content) {
        try {
            PaddedBufferedBlockCipher cipher = CIPHER_THREAD_LOCAL.get();
            lock.lock();
            try {
                cipher.init(true, new ParametersWithIV(new KeyParameter(keyBytes), iv));
                byte[] input = content.getBytes();
                byte[] cipherText = new byte[cipher.getOutputSize(input.length)];
                int outputLen = cipher.processBytes(input, 0, input.length, cipherText, 0);
                cipher.doFinal(cipherText, outputLen);
                return Base64.getEncoder().encodeToString(cipherText);
            } finally {
                cipher.reset();
                lock.unlock();
            }
        } catch (Exception e) {
            log.error("解密错误 {}", content);
        }
        return null;
    }

    public static String decrypt(String content) {
        try {
            PaddedBufferedBlockCipher cipher = CIPHER_THREAD_LOCAL.get();
            lock.lock();
            try {
                cipher.init(false, new ParametersWithIV(new KeyParameter(keyBytes), iv));
                byte[] input = Base64.getDecoder().decode(content);
                byte[] plainText = new byte[cipher.getOutputSize(input.length)];
                int outputLen = cipher.processBytes(input, 0, input.length, plainText, 0);
                cipher.doFinal(plainText, outputLen);
                return new String(plainText).trim(); // Remove padding
            } finally {
                cipher.reset();
                lock.unlock();
            }
        } catch (Exception e) {
            // Handle the exception appropriately
            // For example, log the error and rethrow a custom exception
            throw new RuntimeException("Decryption error", e);
        }
    }

    public static void main(String[] args) throws Exception {
        // 128位密钥
        String plaintext = "Hello, SM4!";
        String encryptedText = encrypt(plaintext);
        System.out.println("加密后的数据 Text: " + encrypt(plaintext));
        System.out.println("解密后的数据：" + Sm4Util.decrypt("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"));
        for (int idx = 0; idx < 200; idx++) {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                System.out.println("解密后的数据：" + Sm4Util.decrypt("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"));
            });
        }
    }

}
