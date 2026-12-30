package net.minecraft.server.packs.repository;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.server.packs.PackResources;
import net.minecraft.world.flag.FeatureFlagSet;
import org.jspecify.annotations.Nullable;

public class PackRepository {
   private final Set<RepositorySource> sources;
   private Map<String, Pack> available = ImmutableMap.of();
   private List<Pack> selected = ImmutableList.of();

   public PackRepository(final RepositorySource... sources) {
      this.sources = ImmutableSet.copyOf(sources);
   }

   public static String displayPackList(final Collection<Pack> packs) {
      StringBuilder out = new StringBuilder();
      for (Pack pack : packs) {
         if (out.length() > 0) {
            out.append(", ");
         }
         out.append(pack.getId());
         if (!pack.getCompatibility().isCompatible()) {
            out.append(" (incompatible)");
         }
      }
      return out.toString();
   }

   public void reload() {
      System.out.println("[26.3-web] PackRepository.reload begin");
      List<String> currentlySelectedNames = new ArrayList<>();
      for (Pack pack : this.selected) {
         currentlySelectedNames.add(pack.getId());
      }
      this.available = this.discoverAvailable();
      System.out.println("[26.3-web] PackRepository.reload discovered " + this.available.size());
      this.selected = this.rebuildSelected(currentlySelectedNames);
      System.out.println("[26.3-web] PackRepository.reload selected " + this.selected.size());
   }

   private Map<String, Pack> discoverAvailable() {
      Map<String, Pack> discovered = Maps.newTreeMap();
      for (RepositorySource source : this.sources) {
         System.out.println("[26.3-web] PackRepository source " + source.getClass().getName());
         source.loadPacks(pack -> discovered.put(pack.getId(), pack));
         System.out.println("[26.3-web] PackRepository source done " + source.getClass().getName());
      }
      return ImmutableMap.copyOf(discovered);
   }

   public boolean isAbleToClearAnyPack() {
      List<Pack> newSelected = this.rebuildSelected(List.of());
      return !this.selected.equals(newSelected);
   }

   public void setSelected(final Collection<String> packs) {
      this.selected = this.rebuildSelected(packs);
   }

   public boolean addPack(final String packId) {
      Pack pack = this.available.get(packId);
      if (pack != null && !this.selected.contains(pack)) {
         List<Pack> selectedCopy = Lists.newArrayList(this.selected);
         selectedCopy.add(pack);
         this.selected = selectedCopy;
         return true;
      } else {
         return false;
      }
   }

   public boolean removePack(final String packId) {
      Pack pack = this.available.get(packId);
      if (pack != null && this.selected.contains(pack)) {
         List<Pack> selectedCopy = Lists.newArrayList(this.selected);
         selectedCopy.remove(pack);
         this.selected = selectedCopy;
         return true;
      } else {
         return false;
      }
   }

   private List<Pack> rebuildSelected(final Collection<String> selectedNames) {
      List<Pack> selectedAndPresent = new ArrayList<>();
      for (String id : selectedNames) {
         Pack pack = this.available.get(id);
         if (pack != null) {
            selectedAndPresent.add(pack);
         }
      }
      for (Pack pack : this.available.values()) {
         if (pack.isRequired() && !selectedAndPresent.contains(pack)) {
            pack.getDefaultPosition().insert(selectedAndPresent, pack, Pack::selectionConfig, false);
         }
      }
      return ImmutableList.copyOf(selectedAndPresent);
   }

   public Collection<String> getAvailableIds() {
      return this.available.keySet();
   }

   public Collection<Pack> getAvailablePacks() {
      return this.available.values();
   }

   public Collection<String> getSelectedIds() {
      Set<String> ids = new LinkedHashSet<>();
      for (Pack pack : this.selected) {
         ids.add(pack.getId());
      }
      return ImmutableSet.copyOf(ids);
   }

   public FeatureFlagSet getRequestedFeatureFlags() {
      FeatureFlagSet result = FeatureFlagSet.of();
      for (Pack pack : this.selected) {
         result = result.join(pack.getRequestedFeatures());
      }
      return result;
   }

   public Collection<Pack> getSelectedPacks() {
      return this.selected;
   }

   public @Nullable Pack getPack(final String id) {
      return this.available.get(id);
   }

   public boolean isAvailable(final String id) {
      return this.available.containsKey(id);
   }

   public List<PackResources> openAllSelected() {
      List<PackResources> out = new ArrayList<>();
      for (Pack pack : this.selected) {
         out.add(pack.open());
      }
      return out;
   }
}
