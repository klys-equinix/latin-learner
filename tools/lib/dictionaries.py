#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Reference dictionary lookup for Latin-Polish translations.

Priority order:
1. Existing project dictionary (slownik_lacina.json) - already curated
2. Wietrzykowski NT dictionary (voc_nt_simple_v2.json) - NT-specific, reliable
3. Machine translation (subagents) - for forms not found above
4. Kazojc2010 dictionary (kazojc2010_lat_pol.json) - LOWEST priority, poor quality.
   Only used as last resort when machine translation also fails.

Usage:
    from dictionaries import DictionaryLookup
    lookup = DictionaryLookup()
    result = lookup.translate('venio')
    # Returns: {lemma, translation, source, confidence}

    # For pipeline: find what needs machine translation
    found, missing = lookup.translate_batch(words, skip_kazojc=True)
    # missing = forms that need subagent/machine translation
"""
import json
import re
from pathlib import Path

# Normalize Latin scholarly notation
LATIN_NORMALIZE = {
    'ě': 'e', 'ā': 'a', 'ē': 'e', 'ī': 'i', 'ō': 'o', 'ū': 'u', 'ȳ': 'y',
    'ă': 'a', 'ĕ': 'e', 'ĭ': 'i', 'ŏ': 'o', 'ŭ': 'u',
    'æ': 'ae', 'œ': 'oe',
}

def normalize_latin(text):
    for k, v in LATIN_NORMALIZE.items():
        text = text.replace(k, v)
    return text.lower().strip()

def infinitive_to_lemma(infinitive):
    """Convert Latin infinitive to 1st person singular (our lemma format)."""
    inf = normalize_latin(infinitive)
    if inf.endswith('are'):
        return inf[:-3] + 'o'
    elif inf.endswith('ere'):
        stem = inf[:-3]
        if stem.endswith(('d', 't', 's', 'x', 'c', 'g')):
            return stem + 'o'
        return stem + 'eo'
    elif inf.endswith('ire'):
        return inf[:-3] + 'io'
    elif inf.endswith('eri'):
        return inf[:-3] + 'eor'
    elif inf.endswith('ari'):
        return inf[:-3] + 'or'
    elif inf.endswith('iri'):
        return inf[:-3] + 'ior'
    elif inf == 'esse':
        return 'sum'
    elif inf == 'ire':
        return 'eo'
    elif inf == 'ferre':
        return 'fero'
    elif inf == 'velle':
        return 'volo'
    elif inf == 'posse':
        return 'possum'
    elif inf == 'fieri':
        return 'fio'
    return inf

class DictionaryLookup:
    """Look up Latin-Polish translations from multiple reference dictionaries."""
    
    def __init__(self, work_dir=None):
        if work_dir is None:
            work_dir = Path(__file__).resolve().parent.parent.parent / 'text_onboarding'
        self.work_dir = Path(work_dir)
        self.dict_dir = self.work_dir / 'dictionaries'
        
        self._project = None   # Our curated dictionary
        self._wietrzykowski = None  # NT-specific dictionary
        self._kazojc = None    # General Latin-Polish dictionary (LOW priority)
        
    def _load_project(self):
        """Load our existing curated dictionary."""
        if self._project is not None:
            return self._project
        path = self.dict_dir / 'slownik_lacina.json'
        self._project = {}
        if path.exists():
            with open(path, 'r', encoding='utf-8') as f:
                data = json.load(f)
            for entry in data:
                lemma = entry['forma_podstawowa']
                self._project[lemma] = {
                    'translation': entry['tlumaczenie'],
                    'proper_noun': entry.get('proprium', False),
                    'forms': {f['forma'].lower(): f['tlumaczenie'] for f in entry['formy']}
                }
        return self._project
    
    def _load_wietrzykowski(self):
        """Load Wietrzykowski NT dictionary."""
        if self._wietrzykowski is not None:
            return self._wietrzykowski
        path = self.dict_dir / 'voc_nt_simple_v2.json'
        self._wietrzykowski = {}
        if path.exists():
            with open(path, 'r', encoding='utf-8') as f:
                self._wietrzykowski = json.load(f)
        return self._wietrzykowski
    
    def _load_kazojc(self):
        """Load Kazojc2010 dictionary (LOW priority - poor quality)."""
        if self._kazojc is not None:
            return self._kazojc
        path = self.dict_dir / 'kazojc2010_lat_pol.json'
        self._kazojc = {}
        if path.exists():
            with open(path, 'r', encoding='utf-8') as f:
                raw = json.load(f)
            # Kazojc format: "word: trans1; trans2; trans3"
            for key, value in raw.items():
                # Remove the "word: " prefix if present
                cleaned = re.sub(r'^[^:]+:\s*', '', value)
                self._kazojc[normalize_latin(key)] = cleaned
        return self._kazojc
    
    def _is_placeholder(self, translation, lemma):
        """Check if translation is just the lemma repeated (placeholder)."""
        t = translation.lower().strip()
        t_clean = re.sub(r'\([^)]*\)', '', t).strip()
        return t_clean == lemma.lower() or t_clean.startswith(lemma.lower() + ' (')
    
    def translate(self, latin_word, include_forms=True, skip_kazojc=False):
        """
        Look up a Latin word and return the best translation.
        
        Priority: project > wietrzykowski > (machine) > kazojc
        
        Args:
            latin_word: The Latin word (lemma or inflected form)
            include_forms: If True, also check inflected forms in project dict
            skip_kazojc: If True, don't check Kazojc (use for pipeline where
                        missing forms go to machine translation instead)
        
        Returns:
            dict with keys: lemma, translation, source, confidence, proper_noun
            or None if not found
        """
        word = normalize_latin(latin_word)
        
        # 1. Check project dictionary (highest priority - already curated)
        project = self._load_project()
        if word in project:
            trans = project[word]['translation']
            if not self._is_placeholder(trans, word):
                return {
                    'lemma': word,
                    'translation': trans,
                    'source': 'project',
                    'confidence': 'high',
                    'proper_noun': project[word]['proper_noun']
                }
        
        # Also check if it's an inflected form in the project dict
        if include_forms:
            for lemma, data in project.items():
                if word in data['forms']:
                    trans = data['forms'][word]
                    if not self._is_placeholder(trans, lemma):
                        return {
                            'lemma': lemma,
                            'translation': trans,
                            'source': 'project_form',
                            'confidence': 'high',
                            'proper_noun': data['proper_noun']
                        }
        
        # 2. Check Wietrzykowski NT dictionary
        wiet = self._load_wietrzykowski()
        if word in wiet:
            return {
                'lemma': word,
                'translation': wiet[word],
                'source': 'wietrzykowski',
                'confidence': 'high',
                'proper_noun': False
            }
        
        # Also try infinitive conversion (Wietrzykowski uses infinitives)
        lemma_guess = infinitive_to_lemma(word)
        if lemma_guess != word and lemma_guess in wiet:
            return {
                'lemma': lemma_guess,
                'translation': wiet[lemma_guess],
                'source': 'wietrzykowski_inf',
                'confidence': 'medium',
                'proper_noun': False
            }
        
        # 3. Kazojc2010 - LOWEST priority, only if not skipped
        if not skip_kazojc:
            kazojc = self._load_kazojc()
            if word in kazojc:
                return {
                    'lemma': word,
                    'translation': kazojc[word],
                    'source': 'kazojc',
                    'confidence': 'low',
                    'proper_noun': False
                }
            
            if lemma_guess != word and lemma_guess in kazojc:
                return {
                    'lemma': lemma_guess,
                    'translation': kazojc[lemma_guess],
                    'source': 'kazojc_inf',
                    'confidence': 'low',
                    'proper_noun': False
                }
        
        # 4. Fall back to project placeholder (better than nothing)
        if word in project:
            return {
                'lemma': word,
                'translation': project[word]['translation'],
                'source': 'project_placeholder',
                'confidence': 'low',
                'proper_noun': project[word]['proper_noun']
            }
        
        return None
    
    def translate_batch(self, words, skip_kazojc=True):
        """
        Look up multiple words. Returns (found, missing) tuple.
        
        By default skip_kazojc=True: forms not found in project/Wietrzykowski
        are returned as 'missing' — they should go to machine translation
        (subagents), NOT to Kazojc which has poor quality.
        
        found: dict word -> result
        missing: list of words needing machine translation
        """
        found = {}
        missing = []
        for word in words:
            result = self.translate(word, skip_kazojc=skip_kazojc)
            if result:
                found[word] = result
            else:
                missing.append(word)
        return found, missing
    
    def stats(self):
        """Return statistics about loaded dictionaries."""
        project = self._load_project()
        wiet = self._load_wietrzykowski()
        kazojc = self._load_kazojc()
        return {
            'project_lemmas': len(project),
            'project_forms': sum(len(d['forms']) for d in project.values()),
            'wietrzykowski_lemmas': len(wiet),
            'kazojc_lemmas': len(kazojc),
        }


if __name__ == '__main__':
    # Quick test
    lookup = DictionaryLookup()
    print("Dictionary stats:", lookup.stats())
    print()
    
    # Test some words
    for word in ['venio', 'audio', 'ecclesia', 'apostolus', 'suscito', 'baptizo', 'xyzabc']:
        result = lookup.translate(word, skip_kazojc=True)
        if result:
            print(f"{word}: {result['translation'][:60]} [{result['source']}]")
        else:
            print(f"{word}: NOT FOUND (needs machine translation)")
