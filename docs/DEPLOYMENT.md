# Deploying for free

The app runs on [Render](https://render.com/docs/free) and the data lives in
[TiDB Cloud Starter](https://docs.pingcap.com/tidbcloud/serverless-faqs/), which speaks the MySQL protocol.
Neither needs a credit card at the time of writing (December 2026).

## 1. Check TiDB compatibility

On GitHub open **Actions**, choose **TiDB compatibility**, and press **Run workflow**. Continue only if it turns green.
It runs the full integration suite, including the concurrency tests, against TiDB.

TiDB parses `CHECK` constraints but does not enforce them by default. The application enforces the same rules, so
this removes a second line of defence and not the first one.

## 2. Create the database

1. Sign up at <https://tidbcloud.com> and create a **Starter** instance in a region near Singapore.
2. Open **SQL Editor** and run `CREATE DATABASE pay_ledger;`
3. Press **Connect**, choose **Java** or **General**, and generate a password. Note the host, the port, and the
   username, which includes a prefix and a dot.

## 3. Create the web service

1. Sign up at <https://render.com> with GitHub.
2. Choose **New**, then **Blueprint**, and select this repository. Render reads `render.yaml`.
3. Fill in the values it asks for:

| Variable | Value |
|---|---|
| `DB_URL` | `jdbc:mysql://HOST:PORT/pay_ledger?sslMode=VERIFY_IDENTITY&connectionTimeZone=UTC` |
| `DB_USERNAME` | The full username, including its prefix |
| `DB_PASSWORD` | The password you generated |
| `DEMO_USER_PASSWORD` | A password you are happy to publish for the customer accounts |
| `DEMO_STAFF_PASSWORD` | A different, private password for the admin and support accounts |

Keep the staff password private: staff can see the email address of anyone who registers.

## 4. Check it

Open `https://YOUR-SERVICE.onrender.com/actuator/health`. It should show `"status":"UP"`.

A free service sleeps after 15 minutes without visitors and takes about a minute to wake up. Say so next to the link
wherever you share it.
