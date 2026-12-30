# Run AquaWise on another Windows PC

## 1. What the PC needs

| | |
|---|---|
| System | Windows 10 or 11, 64 bit, virtualisation on |
| Program | [Docker Desktop](https://www.docker.com/products/docker-desktop/), started. Nothing else: no Java, Node, Python or MySQL |
| Memory | 8 GB free is comfortable. The 14 containers use about 4 GB |
| Disk | 15 GB free |
| Internet | For the first build, and for the weather, climate, soil and map tiles |
| Free ports | 4200, 8180, 8761, 15672, 18080. For monitoring also 3000 and 9090 |

## 2. Get the project

From the ZIP: extract it, for example in `C:\AquaWise`. A short path avoids problems with long file names.
With Git: `git clone -b feature/omar-aquawise-final https://github.com/ghadakhadhraoui/AquaWise_Tunisia_DAS_I1.git AquaWise`
(only after this branch has been pushed).

## 3. Start

Open PowerShell or CMD **in the project folder**, where `aquawise.cmd` is:

```
.\aquawise start
```

The first start downloads and builds everything and takes much longer than the next ones. It ends with
"AquaWise is ready". Then:

```
.\aquawise demo-data
```

creates one demonstration farm for the account `farmer`. It uses the real API, so the water, weather and dates are those of today.
Nothing is copied from another computer. Running it twice changes nothing.

Open <http://localhost:4200>. The demo accounts `farmer`, `farmer2` and `viewer` and their passwords are under `"users"` in
`Documentation/aquawise-realm.json`. They exist only in this local Keycloak.

## 4. Commands

| Command | Does |
|---|---|
| `.\aquawise start` | Builds and starts everything, waits until it is healthy |
| `.\aquawise status` | State of the 14 containers |
| `.\aquawise test` | Live checks with real requests. They create farms named "QA ..." |
| `.\aquawise demo-data` | Demonstration farm. For the second account: `.\aquawise demo-data farmer2` |
| `.\aquawise monitoring` | Prometheus and Grafana: <http://localhost:3000/d/aquawise> |
| `.\aquawise logs ms4` | Last lines of one service |
| `.\aquawise stop` | Stops everything and **keeps the data** |

Never use `docker compose down -v`: it deletes the databases.

## 5. Settings

Nothing has to be changed. The passwords in `Backend/docker-compose.yml` are for a local demonstration. To use your own for the
three administrators, copy `.env.example` to `Backend/.env` **before the first start**.

The leaf model is inside the project (`Backend/leaf-screening/app/model`, 34 MB, MIT licence). The service checks its SHA-256 at
every start.

## 6. Problems

| Problem | Solution |
|---|---|
| "Docker does not answer" | Start Docker Desktop and wait until it says "running" |
| `port is already allocated` | Another program uses a port. `netstat -ano \| findstr :4200` shows it |
| A container is not healthy | `.\aquawise status`, then `.\aquawise logs NAME`. On a slow PC, run `.\aquawise start` again |
| `aquawise` is not recognised | Write `.\aquawise`, and be in the project folder |
| The first weather or season page is slow | MS2 downloads ten years and a soil map once per place. The next time is fast |
| "Weather is unavailable" | No internet, or Open-Meteo is busy. Saved data is still shown |
| Company network with its own certificate | Put the certificate at `Backend/local-build-ca.crt`, `Frontend/local-build-ca.crt` and `Backend/leaf-screening/local-build-ca.crt` |
| Login loop after changing the realm file | Keycloak imports the realm only into an empty volume |

Tested by extracting the archive into a folder with a space in its name and starting it there with empty databases, on the
same computer. It was not tested on a second physical PC.
