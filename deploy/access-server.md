# Log in to the dev server

| | |
|---|---|
| Address | `158.101.238.166` |
| Name | `waha-dev`, on Oracle Cloud, region Jeddah |
| System | Ubuntu 24.04 |
| Admin user | `ubuntu`, who can use `sudo` without a password |
| Login | Only with an SSH key. Passwords are refused |

**This server also runs another application, Waha Shop, with its own database.** A restart of the server stops both.

**Never commit or share a private key.** Only the file that ends in `.pub` may be sent to someone.

## Connect

```bash
ssh ubuntu@158.101.238.166
```

If your key has another file name than `~/.ssh/id_ed25519`, add it: `ssh -i ~/.ssh/<key> ubuntu@158.101.238.166`

The first time, SSH asks whether you trust the server. Type `yes` only if it shows this fingerprint:

```
SHA256:Tr4o7dBfS8oL51kKr4qSMWc8D3XUxkGLQgg2HdYNKOY
```

You are in when the line starts with `ubuntu@waha-dev`. Type `exit` to leave.

### A shorter command

Add this to `~/.ssh/config` on your computer. After that, `ssh waha-dev` is enough.

```
Host waha-dev
  HostName 158.101.238.166
  User ubuntu
  IdentityFile ~/.ssh/id_ed25519
```

## Give another computer or person access

1. On the new computer, copy the **public** key. If there is none, create one first with `ssh-keygen -t ed25519`.

   ```bash
   pbcopy < ~/.ssh/id_ed25519.pub
   ```

2. On a computer that can already log in, add it. Use `>>`: a single `>` would remove everyone else's keys.

   ```bash
   ssh ubuntu@158.101.238.166 "echo '<the public key>' >> ~/.ssh/authorized_keys"
   ```

3. Try it on the new computer: `ssh ubuntu@158.101.238.166`

Whoever has access is an admin of both applications. To take it away, delete their line with `nano ~/.ssh/authorized_keys`
on the server. Keep your own session open until you have checked that you can still log in.

## When it does not work

| Message | What to do |
|---|---|
| `Permission denied (publickey)` | The server does not know this key. Add it as above |
| `Identity file ... not accessible` | The path after `-i` is wrong. See the names with `ls ~/.ssh` |
| `UNPROTECTED PRIVATE KEY FILE` | `chmod 600 ~/.ssh/<key>` |
| `Connection refused`, or nothing happens | The server blocks an address for a while after several failed logins. Wait, or use another network |
| `REMOTE HOST IDENTIFICATION HAS CHANGED` | Stop, and find out why before you connect. It is expected only after the server was rebuilt |

If every key is lost, someone with the Oracle Cloud account can add one through **Compute → Instances → `waha-dev` →
Console connection**. That needs a restart. Do not delete the instance: the databases and their backups are on it.
Adding a key on the page of the instance does nothing for a server that already exists.

## What to do there

| | |
|---|---|
| Is the backend running? | `sudo systemctl status elmistr --no-pager` |
| Its log | `sudo journalctl -u elmistr -n 100 --no-pager` |
| Follow the log | `sudo journalctl -u elmistr -f`, and `Ctrl+C` to stop |
| Restart the backend | `sudo systemctl restart elmistr` |
| Free disk space and memory | `df -h /` and `free -h` |
| Change the settings | [edit-settings.md](edit-settings.md) |
| Open the database | [connect-database.md](connect-database.md) |
| Releases and going back to an older one | [README.md](README.md#everyday-commands) |

Do not run `do-release-upgrade` when the login screen offers a new Ubuntu version: it can break both applications.
`System restart required` is for updates and can wait for a quiet moment.
