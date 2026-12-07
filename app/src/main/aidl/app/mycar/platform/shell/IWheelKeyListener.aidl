package app.mycar.platform.shell;

oneway interface IWheelKeyListener {
    void onWheelPress(int code);
    void onUnavailable();
}
