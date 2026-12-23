export const environment = {
  production: false,
  apiUrls: {
    seguranca: 'http://localhost:8081/api/v1/auth',
    contas: 'http://localhost:8082/api/v1/contas',
    transferencias: 'http://localhost:8083/api/v1/transferencias'
  },
  protectedHosts: ['localhost:8081', 'localhost:8082', 'localhost:8083']
};