import unittest,tempfile
from pathlib import Path
from knowledge import Knowledge
class TestKnowledge(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.path=Path(self.tmp.name)/'db.sqlite';self.k=Knowledge(self.path)
    def tearDown(self):self.tmp.cleanup()
    def test_search(self):
        self.k.replace([{'name':'manual','text':'waveball solenoid valve'}]);self.assertEqual(self.k.search('solenoid')[0]['name'],'manual')
    def test_persist(self):
        self.k.replace([{'name':'manual','text':'waveball'}]);self.assertEqual(len(Knowledge(self.path).search('waveball')),1)
    def test_replace(self):
        self.k.replace([{'name':'manual','text':'waveball'}]);self.k.replace([]);self.assertFalse(self.k.search('waveball'))
    def test_invalid_preserves(self):
        self.k.replace([{'name':'manual','text':'waveball'}]);self.assertRaises(ValueError,self.k.replace,[{}]);self.assertTrue(self.k.search('waveball'))
    def test_query_safety(self):self.assertEqual(self.k.search('" * ()'),[])
    def test_dedupe(self):
        d={'name':'manual','text':'waveball'};self.assertEqual(self.k.replace([d,d]),1)
if __name__=='__main__':unittest.main()
