#Uso del Programa
Antes de ejecutar la aplicación, arrancad el servidor JADE en otra terminal desde
la raíz del repositorio `ClenchDBA`:

```sh
./ejecutar_servidor.sh
```

Dejadlo abierto mientras utilizáis el programa. La aplicación conecta sus agentes
con esa plataforma en `localhost`. Si JADE no está disponible, se cancela el inicio
antes de crear una partida en DBA Lab.

Para realizar uso del programa correctamente, el mismo hace uso de las siguientes variables de entorno:

- DBA_LAB_URL: esta variable debe contener la url a través de la cual se hace uso de la API. 
- DBA_TOKEN: esta variable de contener el token adecuado para poder realizar uso de la API a través del programa.
- DBA_CHALLENGE_ID: esta variable debe ser cambiada en función del challenge a ejecutar. El funcionamiento del programa es dependiente de la modificación de esta variable.


