package edu.uclm.esi.tysweb.simulador.dto;

// Aviso de bealquileres: un ciudadano ha alquilado la bicicleta "matricula", que sale
// del punto de interés de su estación (featureOrigenId) hacia el de la estación de
// destino que eligió bealquileres (featureDestinoId), en "municipio"
public record AlquilerSimuladoDto(Integer matricula, String municipio, String featureOrigenId,
        String featureDestinoId) {
}
