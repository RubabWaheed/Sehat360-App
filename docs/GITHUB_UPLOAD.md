# Upload this project to GitHub from Android Studio

1. Create a free account at <https://github.com>.
2. In Android Studio open the project, then **File → Settings → Version Control → GitHub → + → Log In via GitHub** and allow access in the browser.
3. **Git → GitHub → Share Project on GitHub** (older versions: **VCS → Share Project on GitHub**). Set the name `Sehat360-App`, choose Public or Private, add a description, press **Share**.
4. In the "Add Files for Initial Commit" window make sure `app/google-services.json` is **not** ticked (it is git-ignored, so it should not even appear). Press **Add**.
5. Done: open your repository on github.com. README.md is shown automatically.

Later changes: **Git → Commit** (Ctrl+K), write a message, choose **Commit and Push** (Ctrl+Alt+K).

Command line alternative:

```bash
git init
git add .
git commit -m "Initial commit: Sehat Scan 360"
git branch -M main
git remote add origin https://github.com/<your-username>/Sehat360-App.git
git push -u origin main
```
