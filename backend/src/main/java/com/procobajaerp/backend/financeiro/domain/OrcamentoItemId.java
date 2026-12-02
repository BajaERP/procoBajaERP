package com.procobajaerp.backend.financeiro.domain;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class OrcamentoItemId implements Serializable {

    private static final long serialVersionUID = 1L;

    @Column(name = "orcamento_id", nullable = false)
    private Long orcamentoId;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    protected OrcamentoItemId() {
    }

    public OrcamentoItemId(Long orcamentoId, Long itemId) {
        this.orcamentoId = orcamentoId;
        this.itemId = itemId;
    }

    public Long getOrcamentoId() {
        return orcamentoId;
    }

    public Long getItemId() {
        return itemId;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof OrcamentoItemId outro)) {
            return false;
        }
        return Objects.equals(orcamentoId, outro.orcamentoId) && Objects.equals(itemId, outro.itemId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(orcamentoId, itemId);
    }
}
