# Data Shelf 9.0 - turning on login and Google Drive backup

The app builds and runs WITHOUT any of this (links, nested folders, icons,
themes and local backup all work). Login and Drive backup need your own Firebase project:

1. Get your signing SHA-1 (the keystore in your repo, app/shelf.keystore):
   keytool -list -v -keystore shelf.keystore -alias shelf   (password: datashelf)
2. console.firebase.google.com > Add project > Add Android app
   - Package name: com.blacklabs.datashelf
   - Paste the SHA-1 from step 1 (add SHA-256 too)
3. Build > Authentication > Sign-in method: enable Email/Password, Google,
   Facebook, Microsoft, GitHub, Twitter, Yahoo, Apple (only the ones you want).
   Facebook/GitHub/X/etc each need an App ID + Secret from that company's developer site;
   Firebase shows the exact callback URL to paste there.
4. Download google-services.json and upload it to your GitHub repo at:  app/google-services.json
   (next to app/shelf.keystore - NOT inside the zip)
5. Replace .github/workflows/build.yml with the new build.yml (it copies google-services.json in).
6. Google Drive backup: Google Cloud Console (same project) > APIs & Services >
   enable "Google Drive API"; OAuth consent screen > add scope .../auth/drive.appdata.
   The Android OAuth client with your SHA-1 is created automatically by Firebase.
