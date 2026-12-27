// Tira os prints do README com a aplicação rodando em http://localhost:8080
import { chromium } from 'playwright';

const URL = 'http://localhost:8080';
const navegador = await chromium.launch();
const pagina = await navegador.newPage({
  viewport: { width: 1280, height: 800 }, colorScheme: 'light', locale: 'pt-BR', timezoneId: 'America/Sao_Paulo',
});
const foto = async (nome) => {
  await pagina.waitForLoadState('networkidle');
  await pagina.screenshot({ path: `docs/prints/${nome}.png` });
};

await pagina.goto(URL);
await pagina.getByLabel('Usuário').waitFor();
await foto('login');

await pagina.getByLabel('Usuário').fill('admin');
await pagina.getByLabel('Senha').fill(process.env.ADMIN_PASSWORD);
await pagina.locator('form.login button').click();
await pagina.getByRole('heading', { name: 'Painel' }).waitFor();
await foto('painel');

await pagina.goto(`${URL}/#pedidos`);
await pagina.getByRole('button', { name: 'Detalhes' }).first().waitFor();
await foto('pedidos');

await pagina.goto(`${URL}/#novo`);
await pagina.getByRole('button', { name: 'Adicionar Mouse Logitech' }).click();
await pagina.getByRole('button', { name: 'Criar pedido' }).waitFor();
await foto('novo-pedido');

await pagina.goto(`${URL}/#usuarios`);
await pagina.getByRole('heading', { name: 'Usuários' }).waitFor();
await foto('usuarios');

await navegador.close();
