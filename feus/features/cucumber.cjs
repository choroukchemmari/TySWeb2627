// Configuración de Cucumber para las pruebas de aceptación de feus (Gherkin en español)
module.exports = {
  default: {
    paths: ['features/**/*.feature'],
    requireModule: ['tsx/cjs'],
    require: ['features/support/**/*.ts', 'features/step-definitions/**/*.ts'],
    format: ['progress']
  }
};
