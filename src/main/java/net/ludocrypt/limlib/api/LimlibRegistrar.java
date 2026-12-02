// Credit: Ludocrypt, author of Limlib
// Check out: https://github.com/LudoCrypt/Liminal-Library

package net.ludocrypt.limlib.api;

public interface LimlibRegistrar {

	// Entrypoint key to be used inside fabric.mod.json
    String ENTRYPOINT_KEY = "limlib:registrar";

	void registerHooks();

}
