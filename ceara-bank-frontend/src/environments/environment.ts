export const environment = {
  production: false,
  apiUrls: {
    seguranca: 'http://localhost:8082/v1/seguranca',
    contas: 'http://localhost:8081/api/v1/contas', 
    transferencias: 'http://localhost:8084/api/v1/transferencias'
  },
  protectedHosts: ['localhost:8081', 'localhost:8082', 'localhost:8084']
};