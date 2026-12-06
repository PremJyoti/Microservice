package com.mircro.Mirco1.hostelService;

import com.mircro.Mirco1.Entity.Hostel;
import com.mircro.Mirco1.Exception.CustomException;
import com.mircro.Mirco1.HostelRepository.hostelRepository;
import com.mircro.Mirco1.event.EventType;
import com.mircro.Mirco1.kafka.HostelEventProducer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class HostelService {

    @Autowired
    private hostelRepository hostelRepository;

    @Autowired
    private HostelEventProducer hostelEventProducer;

    public Hostel saveHostel(Hostel hostel) {
        Optional<Hostel> hostelByStudentId = hostelRepository.findHostelByStudentId(hostel.getStudentId());
        if (hostelByStudentId.isPresent()) {
            throw new CustomException("Student with associated hostel already present");
        }
        Hostel saved = hostelRepository.save(hostel);
        hostelEventProducer.publish(EventType.CREATED, saved);
        return saved;
    }

    public List<Hostel> getAllHostel() {
        return hostelRepository.findAll();
    }

    public Hostel getSingleHostel(int hostelid) {
        return hostelRepository.findById(hostelid).orElseThrow(() -> new CustomException("No id found"));
    }

    public List<Hostel> getHostelByStudId(int studId) {
        return hostelRepository.findByStudentId(studId);
    }

    public Optional<Hostel> gethostelByStudentId(int id) {
        return hostelRepository.findHostelByStudentId(id);
    }

    public Hostel updateHostel(int id, Hostel updatedHostel) {
        Hostel existing = hostelRepository.findById(id)
                .orElseThrow(() -> new CustomException("Hostel not found with id: " + id));
        existing.setHostelName(updatedHostel.getHostelName());
        existing.setStudentId(updatedHostel.getStudentId());
        Hostel saved = hostelRepository.save(existing);
        hostelEventProducer.publish(EventType.UPDATED, saved);
        return saved;
    }

    public String deleteHostel(int id) {
        Hostel existing = hostelRepository.findById(id)
                .orElseThrow(() -> new CustomException("Hostel not found with id: " + id));
        hostelRepository.delete(existing);
        hostelEventProducer.publish(EventType.DELETED, existing);
        return "Deleted hostel with id -> " + id;
    }
}
