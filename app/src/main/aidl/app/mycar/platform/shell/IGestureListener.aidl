package app.mycar.platform.shell;

oneway interface IGestureListener {
    void onSwipe(int direction);
    void onUnavailable();
}
