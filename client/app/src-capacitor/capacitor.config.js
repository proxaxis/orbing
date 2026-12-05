const { defineCapacitorConfig } = require('@quasar/app-vite/capacitor');

module.exports = defineCapacitorConfig({
  appId: 'com.veruxen.orbing.app',
  appName: 'Orbing',
  plugins: {
    LocalNotifications: {
      smallIcon: 'ic_notification',
      iconColor: '#1976d2'
    }
  }
});
