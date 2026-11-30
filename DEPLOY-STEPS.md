# Orbital Chemistry: free deployment, step by step

You do these once. Everything else (Dockerfile, settings, image storage) is already in this folder.

## 0. Before copying these files into your project
1. Copy your current `src/main/resources/application.properties` to `src/main/resources/application-local.properties`.
2. Copy this folder's contents into your project root (overwrite when asked), then delete nothing else.
3. Run locally with the profile `local` (IntelliJ: Active profiles = local, or `mvn spring-boot:run -Dspring-boot.run.profiles=local`).

## 1. GitHub
1. github.com > New repository > name `orbital-backend` > do NOT add a README > Create.
2. In your project folder:
   git init
   git add .
   git commit -m "Orbital Chemistry backend"
   git branch -M main
   git remote add origin https://github.com/YOUR-USERNAME/orbital-backend.git
   git push -u origin main
3. Run `git status` first: you should NOT see target, uploads or application-local.properties.

## 2. Database (TiDB Cloud Starter, free)
1. tidbcloud.com > sign up > Create > Starter > name `orbital`, nearest region.
2. Open it > Connect (top right) > Generate password (copy it now) > note host, port 4000, user (looks like xxxxxx.root).
3. SQL editor: CREATE DATABASE orbital_chemistry;   (or use `test`)
4. Your DB_URL:
   jdbc:mysql://HOST:4000/orbital_chemistry?sslMode=VERIFY_IDENTITY&enabledTLSProtocols=TLSv1.2,TLSv1.3

## 3. Backend (Render, free)
1. render.com > sign up with GitHub > New > Web Service > pick `orbital-backend`.
2. Language: Docker. Region: Singapore. Instance type: Free.
3. Environment variables:
   DB_URL, DB_USER (with prefix), DB_PASSWORD
   JWT_SECRET      (PowerShell: $b=New-Object byte[] 32;[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b);[Convert]::ToBase64String($b))
   ADMIN_EMAIL, ADMIN_PASSWORD
   SITE_URL        (http://localhost:5500 for now, change in step 4)
   RAZORPAY_KEY_ID, RAZORPAY_KEY_SECRET, RAZORPAY_WEBHOOK_SECRET
   GOOGLE_CLIENT_ID
   JAVA_TOOL_OPTIONS = -Xmx350m -XX:+UseSerialGC
4. Create Web Service. Wait for "Started OrbitalApplication" in the logs.
5. Open https://YOUR-APP.onrender.com/api/courses : you should see []

## 4. Website (Cloudflare Pages or Netlify, free)
1. In index.html set PROD_API to your Render address (https, no trailing slash) and GOOGLE_CLIENT_ID.
2. Put index.html in a folder. Cloudflare Pages: Create project > Direct Upload. Netlify: drag the folder into Netlify Drop.
3. Render > Environment > change SITE_URL to your new site address (no trailing slash). It restarts by itself.
4. Google Cloud Console > your OAuth client > add the site address under Authorized JavaScript origins.
5. Razorpay > Webhooks > https://YOUR-APP.onrender.com/api/payments/webhook (events: payment.captured, order.paid).

## If something fails
- "No open ports detected": server.port=${PORT:8080} is missing in application.properties.
- Killed / out of memory: set JAVA_TOOL_OPTIONS as above.
- DB errors: use the user WITH its prefix, check the password, keep sslMode=VERIFY_IDENTITY.
- Site says it cannot reach the server: SITE_URL must match your site address exactly.
- First load is slow: the free service sleeps when idle.
