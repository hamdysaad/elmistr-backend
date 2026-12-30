# Connect to the database of the dev server

MySQL only accepts connections from the server itself, so every way in goes through SSH.
Do not open port 3306 to the internet.

**Never commit the database password or a private key, and never paste them into a chat, an issue or a pull request.**

## What you need

- To be able to log in to the server with SSH: see [access-server.md](access-server.md).
- The password of the database user `elmistr`, for DataGrip or IntelliJ.

## In the terminal

```bash
ssh ubuntu@158.101.238.166
sudo mysql elmistr_db        # no password needed
```

```sql
show tables;
select email, phone, status from users limit 10;
exit
```

## In DataGrip or IntelliJ

1. Read the password. Copy only what comes after `DB_PASSWORD=`.

   ```bash
   ssh ubuntu@158.101.238.166 "sudo grep '^DB_PASSWORD=' /etc/elmistr.env"
   ```

2. Choose **+ → Data Source → MySQL**, and download the driver if it asks.

3. On the **SSH/SSL** tab tick **Use SSH tunnel**, click **...**, then **+**:

   | Field | Value |
   |---|---|
   | Host | `158.101.238.166` |
   | Port | `22` |
   | Username | `ubuntu` |
   | Authentication type | Key pair |
   | Private key file | your private key, such as `~/.ssh/id_ed25519` (not the `.pub` file) |
   | Passphrase | empty, unless your key has one |

4. On the **General** tab. The host is `127.0.0.1` because the connection is made from inside the server:

   | Field | Value |
   |---|---|
   | Name | `Elmistr DEV` |
   | Host | `127.0.0.1` |
   | Port | `3306` |
   | User | `elmistr` |
   | Password | from step 1 |
   | Database | `elmistr_db` |

5. Click **Test Connection**, then **OK**.

On the **Options** tab tick **Read-only**, and untick it only while you change something. A colour helps to tell it from your local database.

### In another app

Open a tunnel, leave it running, and connect to `127.0.0.1` on port `3308`:

```bash
ssh -N -L 3308:127.0.0.1:3306 ubuntu@158.101.238.166
```

## When it does not work

| Message | What to do |
|---|---|
| `Permission denied (publickey)` or `Auth fail` | The server does not accept this key, or the user is not `ubuntu` |
| `Access denied for user 'elmistr'` | Copy the password again, without `DB_PASSWORD=` and without spaces |
| `Public Key Retrieval is not allowed` | On the **Advanced** tab set `allowPublicKeyRetrieval` to `true` |
| `Communications link failure` | Check that the SSH tunnel is ticked and the port is `3306` |
| No tables | Right-click the data source, **Tools → Manage Shown Schemas**, and tick `elmistr_db` |

## Before you change data

- Another application has its database on this server too. Check that you are in `elmistr_db`.
- Make a backup:

  ```bash
  sudo sh -c 'umask 077; mysqldump --single-transaction elmistr_db > /root/elmistr-before.sql'
  ```

- Do not change tables by hand. Add a Flyway migration, or the next deploy may fail.
- Never edit `flyway_schema_history` here.
