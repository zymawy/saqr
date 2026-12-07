package app.mycar.platform.shell;

import app.mycar.platform.shell.IGestureListener;
import app.mycar.platform.shell.IWheelKeyListener;
import android.view.Surface;

interface ICarShell {
    void destroy() = 16777114;
    int[] taskOn(String packageName) = 0;
    boolean moveTask(int rootId, int displayId) = 1;
    boolean forceStop(String packageName) = 2;
    boolean startGestureMonitor(int width, int height, float density, IGestureListener listener) = 3;
    boolean moveForegroundTask(int displayId) = 4;
    boolean moveRunningApp(String packageName, int displayId) = 5;
    int openMiddleStrip(in Surface surface, IBinder owner, int regionWidth, int zoomPercent) = 6;
    boolean sendMiddleStripApp(int displayId, String packageName, String activityName) = 7;
    String[] middleStripOccupancy(int displayId) = 8;
    void closeMiddleStrip(int displayId) = 9;
    boolean returnMiddleStripForeground(int displayId) = 10;
    boolean resizeMiddleStrip(int displayId, int regionWidth, int zoomPercent) = 11;
    void setMiddleStripVisible(int displayId, boolean visible) = 12;
    boolean watchShizukuServer(IBinder server) = 13;
    String[] runningApps() = 14;
    boolean media(int action) = 15;
    String activeMediaPackage() = 16;
    boolean startWheelWatcher(IWheelKeyListener listener) = 17;
}
