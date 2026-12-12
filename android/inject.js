<script>
/* Added by the Android build (android/inject.js) at the top of index.html, only inside the APK:
   - vibration goes through the app (the WebView has no navigator.vibrate of its own);
   - the page's own full-screen request is hidden: the app is full screen already. */
(function(){
  try{
    if(window.VVAndroid){
      Object.defineProperty(navigator, 'vibrate', {configurable: true, value: function(p){
        try{ VVAndroid.vibrate(JSON.stringify(p)); }catch(e){} return true; }});
    }
  }catch(e){}
  try{ Element.prototype.requestFullscreen = undefined; Element.prototype.webkitRequestFullscreen = undefined; }catch(e){}
})();
</script>
