import { randomBytes } from 'node:crypto';
import { writeFile } from 'node:fs/promises';

const file = new URL('../.env.defensa', import.meta.url);
const variables = {
  DB_USER: 'gas_app',
  DB_ROOT_PASSWORD: randomBytes(24).toString('hex'),
  DB_PASSWORD: randomBytes(24).toString('hex'),
  JWT_SECRET_BASE64: randomBytes(32).toString('base64'),
  DISPATCH_INTERNAL_TOKEN: randomBytes(32).toString('hex'),
  FRONTEND_ORIGIN: 'http://localhost:5173',
  COOKIE_SECURE: 'false',
  COOKIE_SAME_SITE: 'Lax',
  APP_PUBLIC_DOCS: 'true',
  ADMIN_EMAIL: 'admin@gas-volcan.test',
  ADMIN_PASSWORD: randomBytes(18).toString('base64url'),
};

const contents = Object.entries(variables).map(([name, value]) => `${name}=${value}`).join('\n');
try {
  await writeFile(file, `${contents}\n`, { flag: 'wx', mode: 0o600 });
  console.log('Configuración local creada. Consulta ADMIN_EMAIL y ADMIN_PASSWORD en .env.defensa.');
} catch (error) {
  if (error.code !== 'EEXIST') throw error;
  console.log('Se conservó .env.defensa existente.');
}
