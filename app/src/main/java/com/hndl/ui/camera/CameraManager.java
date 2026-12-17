package com.hndl.ui.camera;

import android.util.Log;

import com.blankj.utilcode.util.LogUtils;
import com.blankj.utilcode.util.ThreadUtils;
import com.quectel.qcarapi.helper.QCarCamInDetectHelper;
import com.quectel.qcarapi.stream.QCarCamera;
import com.quectel.qcarapi.util.QCarError;
import com.quectel.qcarapi.util.QCarLog;

public class CameraManager {
    private CameraManager() {
        try {
            QCarLog.setModuleLogLevel(QCarLog.LOG_MODULE_APP);
            QCarLog.setTagLogLevel(Log.ERROR);
        } catch (Throwable e) {
            // 模拟器预览无 AHD 原生库时跳过；真机行为不变
            Log.w("CameraManager", "QCarLog init skipped (emulator preview)", e);
        }
    }

    private static CameraManager instance;

    public static CameraManager getInstance() {
        if (instance == null) {
            synchronized (CameraManager.class) {
                if (instance == null) {
                    instance = new CameraManager();
                }
            }
        }
        return instance;
    }

    public void openCamera(int csi,int inputNum,int inputType){
        QCarCamera carCamera;
        try {
            carCamera = GUtilMain.getQCamera(csi);
        } catch (Throwable e) {
            Log.w("CameraManager", "openCamera skipped (emulator preview)", e);
            return;
        }
        if (carCamera != null){
            int count = 0;
            while (count < 10) {
                int ret = carCamera.cameraOpen(inputNum, inputType);
                if (ret == 0) {
                    break;
                } else {
                    count++;
                    try {
                        Thread.sleep(300);
                    } catch (InterruptedException e) {
                        e.printStackTrace();
                    }
                }
            }
            carCamera.registerOnErrorCB(new QCarError.OnErrorCB() {
                @Override
                public void onError(int i, int i1, byte[] bytes, int i2, int i3) {
                    LogUtils.e("errorType:"+i+"  errorCode:"+i1+"  csiNum:"+i2+"   channelName:"+i3+bytes.toString());
                }
            });
        }
    }

    public void closeCamera(int csi){
        synchronized (this) {
            try {
                wait(50);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }

        ThreadUtils.executeByIo(new ThreadUtils.SimpleTask<Object>() {
            @Override
            public Object doInBackground() throws Throwable {
                try {
                    QCarCamera carCamera = GUtilMain.getQCamera(csi);
                    if (carCamera != null) {
                        carCamera.cameraClose();  // 关闭ais_server，必须保证最后关闭
                        carCamera.release();  // 关闭ais_server，必须保证最后关闭
                    }
                    GUtilMain.removeQCamera(csi);
                } catch (Throwable e) {
                    Log.w("CameraManager", "closeCamera skipped (emulator preview)", e);
                }

                return null;
            }

            @Override
            public void onSuccess(Object result) {

            }
        });
    }

    public QCarCamera getCarCamera(int csi) {
        try {
            return GUtilMain.getQCamera(csi);
        } catch (Throwable e) {
            Log.w("CameraManager", "getCarCamera skipped (emulator preview)", e);
            return null;
        }
    }
}
