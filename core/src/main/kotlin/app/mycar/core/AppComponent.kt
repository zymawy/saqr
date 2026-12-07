package app.mycar.core

data class AppComponent(val packageName: String, val activityClassName: String) {
    init {
        require(packageName.isNotBlank()) { "Package name must not be blank" }
        require(activityClassName.isNotBlank()) { "Activity class name must not be blank" }
    }
}
