# HTTPS and environment domains

> **Current status:** DNS and TLS for Development are deferred. The current
> `Deploy - Development` workflow intentionally uses HTTP through the Traefik
> Load Balancer and does not require a hostname or certificate secrets.

La aplicación separa los entornos mediante dominios controlados por el proyecto:

| Entorno | URL | Estado |
|---|---|---|
| DEV | `http://<TRAEFIK_LOAD_BALANCER>` | HTTP temporal en EKS `lallastra-dev` |
| PROD | `https://chatbotlallastra.es` | Se configurará posteriormente |

La dirección actual de DEV se obtiene en el resumen del workflow
`Deploy - Development` o con:

```powershell
kubectl get service traefik --namespace traefik
```

Cuando el DNS esté disponible, el subdominio DEV usará un registro DNS
`CNAME` hacia el hostname del Load Balancer de Traefik. No se debe usar una IP
del Load Balancer porque puede cambiar.

## Certificado Let's Encrypt con Certbot

Estas instrucciones se aplicarán cuando se habilite HTTPS; no son necesarias
para el despliegue HTTP actual.

Los certificados de Let's Encrypt tienen una validez de 90 días. En esta
primera etapa se utiliza Certbot con un desafío DNS manual. El certificado y
la clave privada no se guardan en el repositorio.

En Windows se puede ejecutar Certbot desde WSL o desde Docker. Ejemplo con
Docker Desktop y PowerShell:

```powershell
$certbotData = Join-Path (Get-Location) '.certbot'
New-Item -ItemType Directory -Force $certbotData | Out-Null

docker run --rm -it `
  -v "${certbotData}:/etc/letsencrypt" `
  certbot/certbot certonly --manual --preferred-challenges dns `
  --email <EMAIL> --agree-tos --no-eff-email `
  -d dev.chatbotlallastra.es
```

Cuando Certbot lo solicite, se debe crear en DonDominio un registro TXT:

```text
Tipo:   TXT
Host:   _acme-challenge.dev
Valor:  <TOKEN_MOSTRADO_POR_CERTBOT>
TTL:    Por defecto
```

Después de que el registro TXT se propague, se continúa la ejecución de
Certbot. Los archivos generados estarán en:

```text
.certbot/live/dev.chatbotlallastra.es/fullchain.pem
.certbot/live/dev.chatbotlallastra.es/privkey.pem
```

## Secretos de GitHub

Cuando se habilite TLS, el workflow `Deploy - Development` volverá a esperar
estos secretos en el entorno `Development`:

- `DEV_TLS_CERTIFICATE`: contenido completo de `fullchain.pem`.
- `DEV_TLS_PRIVATE_KEY`: contenido completo de `privkey.pem`.

Se pueden cargar desde PowerShell sin mostrar su contenido:

```powershell
Get-Content -Raw .\.certbot\live\dev.chatbotlallastra.es\fullchain.pem |
  gh secret set DEV_TLS_CERTIFICATE `
    --env Development `
    --repo DiegusNueva/chat-bot-lallastra

Get-Content -Raw .\.certbot\live\dev.chatbotlallastra.es\privkey.pem |
  gh secret set DEV_TLS_PRIVATE_KEY `
    --env Development `
    --repo DiegusNueva/chat-bot-lallastra
```

Cuando se habilite TLS, se ejecutará manualmente el workflow:

```powershell
gh workflow run "Deploy - Development" `
  --repo DiegusNueva/chat-bot-lallastra
```

El workflow volverá a crear o actualizar el secreto Kubernetes
`lallastra-dev-tls`, configurará Traefik para `web` y `websecure`, y redirigirá
HTTP a HTTPS.

## Renovación

El desafío DNS manual no renueva el certificado por sí solo. Antes de que
expire, se debe repetir la emisión con Certbot, actualizar ambos secretos de
GitHub y volver a ejecutar el workflow. Posteriormente se podrá automatizar
con un proveedor DNS compatible o con cert-manager.

El dominio PROD tendrá un certificado y una configuración independiente
cuando se cree su Load Balancer.
