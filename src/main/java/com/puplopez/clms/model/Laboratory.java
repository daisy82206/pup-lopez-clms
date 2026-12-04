package com.puplopez.clms.model;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

@Entity
@Table(name = "laboratories")
public class Laboratory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer labId;

    @Column(nullable = false, length = 100)
    private String labName;

    @Column(length = 40)
    private String status = "Operational";

    @OneToMany(mappedBy = "laboratory", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @OrderBy("computerNumber ASC")
    private List<Computer> computers = new ArrayList<>();

    public Integer getLabId() {
        return labId;
    }

    public void setLabId(Integer labId) {
        this.labId = labId;
    }

    public String getLabName() {
        return labName;
    }

    public void setLabName(String labName) {
        this.labName = labName;
    }

    public String getStatus() {
        return (status == null || status.isBlank()) ? "Operational" : status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public List<Computer> getComputers() {
        return computers;
    }

    public void setComputers(List<Computer> computers) {
        this.computers = computers;
    }
}