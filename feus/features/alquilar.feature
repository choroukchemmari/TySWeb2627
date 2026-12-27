# language: es
Característica: Alquilar una bicicleta por parte de un usuario existente
  Como ciudadano registrado que ha pagado los 100 euros
  quiero alquilar una bicicleta en la estación más cercana
  para moverme por el municipio

  # Escenario normal (6.2.2 del enunciado). Es independiente de los demás: inicia sesión él mismo,
  # espera a que el ciudadano no deba ninguna bici y al final espera a que el simulador la deje,
  # así se puede repetir tantas veces como se quiera sin tocar la base de datos ni el backend.
  Escenario: Un ciudadano alquila una bicicleta en la estación más cercana
    Dado que el ciudadano de pruebas ha iniciado sesión con el doble factor
    Y que el ciudadano no debe ninguna bicicleta
    Y que hay al menos una bicicleta disponible en la estación más cercana
    Cuando pulsa el botón "Alquilar una bicicleta"
    Entonces ve la estación más cercana con sus bicicletas
    Cuando pulsa "Alquilar" en la primera bicicleta de la lista
    Entonces se muestra "Tienes alquilada la bicicleta" con la matrícula elegida
    Y el servidor confirma que el ciudadano debe esa bicicleta
    Cuando el simulador lleva la bicicleta a la estación de destino
    Entonces el ciudadano ya no debe ninguna bicicleta
