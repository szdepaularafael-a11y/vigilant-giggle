package nexus.tx;

import java.util.Optional;

/** Ponte para os adaptadores: restaura e relê o estado de uma entrada. */
public interface Restorer {
    boolean restore(TxEntry e);
    Optional<String> readCurrent(TxEntry e);
}
